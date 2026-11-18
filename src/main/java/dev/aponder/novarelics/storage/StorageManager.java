package dev.aponder.novarelics.storage;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.storage.model.PlayerData;
import org.apache.logging.log4j.core.config.Configurator;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * Persistence facade.
 *
 * <ul>
 *   <li>All writes run on one dedicated writer thread (never the server thread, NR-011) and are
 *       executed in order. {@link #disconnect()} drains that queue before closing the pool, so
 *       nothing queued at shutdown is lost (NR-024).</li>
 *   <li>Player data is loaded during AsyncPlayerPreLoginEvent ({@link #preload(UUID)}).</li>
 *   <li>If neither the configured backend nor the SQLite fallback can start, {@link #connect()}
 *       returns false and the plugin disables itself instead of failing later (NR-024).</li>
 * </ul>
 */
public class StorageManager {

    private final NovaRelics plugin;
    private StorageProvider provider;
    private final Map<UUID, PlayerData> playerCache = new ConcurrentHashMap<>();
    private ExecutorService writer;

    public StorageManager(NovaRelics plugin) {
        this.plugin = plugin;
    }

    /** @return false if no storage backend could be started */
    public boolean connect() {
        try {
            Configurator.setLevel("dev.aponder.novarelics.libs.hikari", org.apache.logging.log4j.Level.WARN);
        } catch (Throwable ignored) {
            // log4j-core not present: Hikari simply logs at its default level
        }

        String type = plugin.getConfigManager().getMainConfig()
                .getString("storage.type", "SQLITE").toUpperCase();
        provider = type.equals("MYSQL") ? new MySQLProvider(plugin) : new SQLiteProvider(plugin);
        try {
            provider.connect();
        } catch (Exception e) {
            if (provider instanceof MySQLProvider) {
                plugin.getLogger().log(Level.SEVERE, "Failed to connect to MySQL! Falling back to SQLite.", e);
                provider.disconnect();
                provider = new SQLiteProvider(plugin);
                try {
                    provider.connect();
                } catch (Exception ex) {
                    plugin.getLogger().log(Level.SEVERE, "SQLite fallback also failed!", ex);
                    provider.disconnect();
                    provider = null;
                    return false;
                }
            } else {
                plugin.getLogger().log(Level.SEVERE, "Failed to open SQLite storage!", e);
                provider.disconnect();
                provider = null;
                return false;
            }
        }
        writer = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "NovaRelics-Storage");
            t.setDaemon(true);
            return t;
        });
        runAsync(() -> provider.purgeExpiredCooldowns(System.currentTimeMillis()));
        return true;
    }

    public boolean isConnected() { return provider != null; }

    public void disconnect() {
        if (provider == null) return;
        // Queue a final save of every cached player, then drain the writer before closing the pool.
        playerCache.values().forEach(data -> {
            data.setLastSeen(System.currentTimeMillis());
            PlayerData snapshot = data.snapshot();
            runAsync(() -> provider.savePlayer(snapshot));
        });
        playerCache.clear();
        if (writer != null) {
            writer.shutdown();
            try {
                if (!writer.awaitTermination(15, TimeUnit.SECONDS)) {
                    plugin.getLogger().warning("Storage writes did not finish within 15 s; some data may be lost.");
                    writer.shutdownNow();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        provider.disconnect();
        provider = null;
    }

    /** Runs {@code task} on the storage writer thread (or inline if storage is shutting down). */
    public void runAsync(Runnable task) {
        Runnable safe = () -> {
            try {
                task.run();
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Storage task failed", e);
            }
        };
        if (writer != null && !writer.isShutdown()) writer.execute(safe);
        else safe.run();
    }

    /** Waits until every write queued so far has completed (tests and shutdown). */
    public void flush() {
        if (writer == null || writer.isShutdown()) return;
        try {
            writer.submit(() -> { }).get(15, TimeUnit.SECONDS);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Storage flush failed", e);
        }
    }

    // ---------------------------------------------------------------- players

    /** Loads a player's data into the cache. Call off the main thread (pre-login). */
    public void preload(UUID uuid) {
        if (provider == null) return;
        playerCache.computeIfAbsent(uuid, id -> provider.loadPlayer(id));
    }

    /**
     * Cached player data. Normally already present thanks to {@link #preload(UUID)}; otherwise
     * it is loaded synchronously as a fallback (e.g. data for a player who joined before a reload).
     */
    public PlayerData getPlayer(UUID uuid) {
        return playerCache.computeIfAbsent(uuid, id -> provider == null ? new PlayerData(id) : provider.loadPlayer(id));
    }

    public void savePlayer(UUID uuid) {
        PlayerData data = playerCache.get(uuid);
        if (data != null) {
            PlayerData snapshot = data.snapshot();
            runAsync(() -> provider.savePlayer(snapshot));
        }
    }

    public void unloadPlayer(UUID uuid) {
        PlayerData data = playerCache.remove(uuid);
        if (data != null) {
            data.setLastSeen(System.currentTimeMillis());
            PlayerData snapshot = data.snapshot(); // never serialise a set the main thread may still mutate
            runAsync(() -> provider.savePlayer(snapshot));
        }
    }

    // ---------------------------------------------------------------- cooldowns

    /** Active cooldowns of a player. Blocking: call off the main thread. */
    public Map<String, Long> loadCooldowns(UUID uuid) {
        return provider == null ? Map.of() : provider.loadCooldowns(uuid, System.currentTimeMillis());
    }

    public boolean isOnCooldown(UUID uuid, String key) {
        return getRemainingCooldown(uuid, key) > 0;
    }

    /** Blocking read straight from the database (diagnostics/tests; gameplay reads use the cache). */
    public long getRemainingCooldown(UUID uuid, String key) {
        long now = System.currentTimeMillis();
        long expires = provider.getCooldownExpiry(uuid, key);
        return Math.max(0, expires - now);
    }

    /** Asynchronous write. */
    public void setCooldown(UUID uuid, String key, long durationMillis) {
        long expiresAt = System.currentTimeMillis() + durationMillis;
        runAsync(() -> provider.setCooldown(uuid, key, expiresAt));
    }

    /** Asynchronous delete. */
    public void clearCooldown(UUID uuid, String key) {
        runAsync(() -> provider.removeCooldown(uuid, key));
    }

    public int getCharges(UUID uuid, String itemUuid, String relicId) {
        return provider.getCharges(uuid, itemUuid, relicId);
    }

    public void setCharges(UUID uuid, String itemUuid, String relicId, int charges) {
        runAsync(() -> provider.setCharges(uuid, itemUuid, relicId, charges));
    }

    public StorageProvider getProvider() { return provider; }

    public String getProviderName() {
        return provider instanceof MySQLProvider ? "MySQL" : "SQLite";
    }
}
