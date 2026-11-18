package dev.aponder.novarelics.storage.model;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class PlayerData {

    private final UUID uuid;
    private final Set<String> discoveredRelics;
    private long lastSeen;

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
        // Concurrent: mutated on the main thread while a snapshot may be saved on the writer thread
        this.discoveredRelics = java.util.concurrent.ConcurrentHashMap.newKeySet();
        this.lastSeen = System.currentTimeMillis();
    }

    public UUID getUuid() { return uuid; }

    /** Independent copy for asynchronous saving. */
    public PlayerData snapshot() {
        PlayerData copy = new PlayerData(uuid);
        copy.discoveredRelics.addAll(discoveredRelics);
        copy.lastSeen = lastSeen;
        return copy;
    }

    public Set<String> getDiscoveredRelics() { return discoveredRelics; }

    public void addDiscovered(String relicId) { discoveredRelics.add(relicId); }

    public boolean hasDiscovered(String relicId) { return discoveredRelics.contains(relicId); }

    public long getLastSeen() { return lastSeen; }

    public void setLastSeen(long lastSeen) { this.lastSeen = lastSeen; }

    public int getDiscoveredCount() { return discoveredRelics.size(); }
}
