package dev.aponder.novarelics.cooldown;

import dev.aponder.novarelics.NovaRelics;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.util.MiniMsg;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Relic cooldowns.
 *
 * <p>The in-memory map is always the source of truth for reads, so checking a cooldown never
 * touches the database on the main thread (NR-011). With {@code cooldown.storage: DATABASE},
 * changes are additionally written behind to SQL on the storage writer thread, and a player's
 * cooldowns are loaded during {@code AsyncPlayerPreLoginEvent} (off the main thread).
 */
public class CooldownManager {

    public static final UUID GLOBAL_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final NovaRelics plugin;
    // uuid -> (cooldownKey -> expiresAt epoch millis)
    private final Map<String, Map<String, Long>> memoryCache = new ConcurrentHashMap<>();
    private final boolean useDatabase;

    public CooldownManager(NovaRelics plugin) {
        this.plugin = plugin;
        this.useDatabase = "DATABASE".equalsIgnoreCase(
                plugin.getConfigManager().getMainConfig()
                        .getString("cooldown.storage", "MEMORY"));
        if (useDatabase) {
            // Global cooldowns are shared by everyone: load them once, off the main thread.
            plugin.getStorageManager().runAsync(() -> load(GLOBAL_UUID,
                    plugin.getStorageManager().loadCooldowns(GLOBAL_UUID)));
        }
    }

    public boolean usesDatabase() { return useDatabase; }

    /** Puts persisted cooldowns into the cache (called off the main thread at pre-login). */
    public void load(UUID uuid, Map<String, Long> expiries) {
        if (expiries == null || expiries.isEmpty()) return;
        memoryCache.computeIfAbsent(uuid.toString(), k -> new ConcurrentHashMap<>()).putAll(expiries);
    }

    public boolean isOnCooldown(Player player, RelicDefinition relic) {
        String key = buildKey(player.getUniqueId(), relic);
        return getRemainingMs(key, resolveUuid(player, relic)) > 0;
    }

    public long getRemainingSeconds(Player player, RelicDefinition relic) {
        String key = buildKey(player.getUniqueId(), relic);
        return getRemainingMs(key, resolveUuid(player, relic)) / 1000L;
    }

    public void applyCooldown(Player player, RelicDefinition relic) {
        long durationSec = relic.getCooldownSeconds();
        if (durationSec <= 0) return;
        set(resolveUuid(player, relic), buildKey(player.getUniqueId(), relic), durationSec * 1000L);
    }

    public void clearCooldown(Player player, RelicDefinition relic) {
        String key = buildKey(player.getUniqueId(), relic);
        UUID uuid = resolveUuid(player, relic);
        Map<String, Long> map = memoryCache.get(uuid.toString());
        if (map != null) map.remove(key);
        if (useDatabase) plugin.getStorageManager().clearCooldown(uuid, key);
    }

    /**
     * Shortens the active cooldown of {@code relic} by {@code percent} (0-100).
     *
     * @return false if the relic was not on cooldown
     */
    public boolean reduce(Player player, RelicDefinition relic, double percent) {
        String key = buildKey(player.getUniqueId(), relic);
        UUID uuid = resolveUuid(player, relic);
        long remaining = getRemainingMs(key, uuid);
        if (remaining <= 0) return false;
        double factor = Math.max(0.0, Math.min(1.0, 1.0 - percent / 100.0));
        set(uuid, key, (long) (remaining * factor));
        return true;
    }

    private void set(UUID uuid, String key, long durationMs) {
        memoryCache.computeIfAbsent(uuid.toString(), k -> new ConcurrentHashMap<>())
                .put(key, System.currentTimeMillis() + durationMs);
        if (useDatabase) plugin.getStorageManager().setCooldown(uuid, key, durationMs); // async write
    }

    /** player uuid + cooldown key -> last time the "on cooldown" message was sent (NR-027). */
    private final Map<String, Long> lastNotice = new ConcurrentHashMap<>();
    private static final long NOTICE_INTERVAL_MS = 2000L;

    public void notifyPlayer(Player player, RelicDefinition relic) {
        if (!plugin.getConfigManager().getMainConfig()
                .getBoolean("cooldown.notify-on-cooldown", true)) return;
        // NR-027: passive triggers (move, damage, break...) can fire many times a second; tell the
        // player at most once every 2 seconds per relic instead of flooding chat.
        String noticeKey = player.getUniqueId() + "|" + buildKey(player.getUniqueId(), relic);
        long now = System.currentTimeMillis();
        Long last = lastNotice.get(noticeKey);
        if (last != null && now - last < NOTICE_INTERVAL_MS) return;
        lastNotice.put(noticeKey, now);
        long remaining = getRemainingSeconds(player, relic);
        String msg = plugin.getConfigManager().getMessage("cooldown-active",
                "<time>", String.valueOf(remaining));
        MiniMsg.send(player, MiniMsg.parse(msg));
    }

    private long getRemainingMs(String key, UUID uuid) {
        Map<String, Long> map = memoryCache.get(uuid.toString());
        if (map == null) return 0;
        Long expires = map.get(key);
        if (expires == null) return 0;
        long remaining = expires - System.currentTimeMillis();
        if (remaining <= 0) {
            map.remove(key);
            return 0;
        }
        return remaining;
    }

    private String buildKey(UUID playerUuid, RelicDefinition relic) {
        String sharedKey = relic.getCooldownSharedKey();
        if (sharedKey != null && !sharedKey.isEmpty()) {
            return "shared:" + sharedKey;
        }
        return "relic:" + relic.getId();
    }

    private UUID resolveUuid(Player player, RelicDefinition relic) {
        if (relic.getCooldownType() == CooldownType.GLOBAL) {
            return GLOBAL_UUID;
        }
        return player.getUniqueId();
    }

    /**
     * Called when a player leaves: drops only <em>expired</em> entries. Active cooldowns are
     * kept so disconnecting and reconnecting cannot reset them (NR-010). Memory stays bounded
     * by (players seen recently) x (relics with an active cooldown).
     */
    public void pruneExpired(UUID uuid) {
        long now = System.currentTimeMillis();
        String prefix = uuid + "|";
        lastNotice.keySet().removeIf(k -> k.startsWith(prefix));
        memoryCache.computeIfPresent(uuid.toString(), (k, map) -> {
            map.values().removeIf(expiresAt -> expiresAt <= now);
            return map.isEmpty() ? null : map;
        });
    }
}
