package dev.aponder.novarelics.storage;

import dev.aponder.novarelics.storage.model.PlayerData;

import java.util.UUID;

public interface StorageProvider {

    void connect() throws Exception;

    void disconnect();

    void createTables();

    PlayerData loadPlayer(UUID uuid);

    void savePlayer(PlayerData data);

    long getCooldownExpiry(UUID uuid, String cooldownKey);

    void setCooldown(UUID uuid, String cooldownKey, long expiresAt);

    void removeCooldown(UUID uuid, String cooldownKey);

    /** Cooldown key -> expiry (epoch ms) for every cooldown of {@code uuid} still active at {@code now}. */
    java.util.Map<String, Long> loadCooldowns(UUID uuid, long now);

    /** Deletes cooldown rows that expired before {@code now} (they are never read again). */
    void purgeExpiredCooldowns(long now);

    int getCharges(UUID uuid, String itemUuid, String relicId);

    void setCharges(UUID uuid, String itemUuid, String relicId, int charges);
}
