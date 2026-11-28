package dev.aponder.novarelics.storage;

import dev.aponder.novarelics.storage.model.PlayerData;
import dev.aponder.novarelics.support.PluginTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Behaviour every {@link StorageProvider} must have, run against each backend:
 * {@link SqliteContractTest}, {@link MySqlDialectContractTest} (H2 in MySQL mode, local) and
 * {@link MySqlLiveContractTest} (a real MySQL server, CI only).
 */
abstract class StorageProviderContract extends PluginTestBase {

    protected StorageProvider provider;

    /** A connected provider with empty tables. */
    protected abstract StorageProvider open() throws Exception;

    @BeforeEach
    void openProvider() throws Exception {
        provider = open();
        provider.createTables(); // idempotent
    }

    @AfterEach
    void closeProvider() {
        if (provider != null) provider.disconnect();
    }

    @Test
    void unknownPlayerLoadsEmpty() {
        PlayerData d = provider.loadPlayer(UUID.randomUUID());
        assertTrue(d.getDiscoveredRelics().isEmpty());
        assertEquals(java.util.Set.of(), java.util.Set.copyOf(d.getDiscoveredRelics()));
    }

    @Test
    void playerDataRoundTripsAndUpserts() {
        UUID id = UUID.randomUUID();
        PlayerData d = new PlayerData(id);
        d.addDiscovered("a");
        d.addDiscovered("b");
        d.setLastSeen(1234);
        provider.savePlayer(d);
        PlayerData back = provider.loadPlayer(id);
        assertEquals(java.util.Set.of("a", "b"), java.util.Set.copyOf(back.getDiscoveredRelics()));
        assertEquals(1234, back.getLastSeen());

        d.addDiscovered("c");
        d.setLastSeen(5678);
        provider.savePlayer(d);
        back = provider.loadPlayer(id);
        assertEquals(3, back.getDiscoveredRelics().size());
        assertEquals(5678, back.getLastSeen());
    }

    @Test
    void hostileStringsAreStoredLiterally() {
        UUID id = UUID.randomUUID();
        String key = "x'); DROP TABLE nr_cooldowns; --";
        provider.setCooldown(id, key, 99);
        assertEquals(99, provider.getCooldownExpiry(id, key));
        assertEquals(0, provider.getCooldownExpiry(id, "x"));
    }

    @Test
    void cooldownUpsertRemoveLoadAndPurge() {
        UUID id = UUID.randomUUID(), other = UUID.randomUUID();
        assertEquals(0, provider.getCooldownExpiry(id, "k"));
        provider.setCooldown(id, "k", 100);
        provider.setCooldown(id, "k", 200);
        assertEquals(200, provider.getCooldownExpiry(id, "k"));
        provider.setCooldown(id, "old", 50);
        provider.setCooldown(other, "k", 300);

        Map<String, Long> live = provider.loadCooldowns(id, 150);
        assertEquals(Map.of("k", 200L), live, "expired rows and other players' rows are excluded");

        provider.purgeExpiredCooldowns(150);
        assertEquals(0, provider.getCooldownExpiry(id, "old"));
        assertEquals(200, provider.getCooldownExpiry(id, "k"));

        provider.removeCooldown(id, "k");
        assertEquals(0, provider.getCooldownExpiry(id, "k"));
        assertEquals(300, provider.getCooldownExpiry(other, "k"));
    }

    @Test
    void chargesDefaultToMinusOneAndUpsert() {
        UUID id = UUID.randomUUID();
        assertEquals(-1, provider.getCharges(id, "item", "relic"));
        provider.setCharges(id, "item", "relic", 5);
        provider.setCharges(id, "item", "relic", 2);
        assertEquals(2, provider.getCharges(id, "item", "relic"));
        assertEquals(-1, provider.getCharges(id, "other-item", "relic"));
    }

    @Test
    void failuresAfterDisconnectAreContained() {
        provider.disconnect();
        UUID id = UUID.randomUUID();
        assertDoesNotThrow(() -> {
            assertTrue(provider.loadPlayer(id).getDiscoveredRelics().isEmpty());
            provider.savePlayer(new PlayerData(id));
            assertEquals(0, provider.getCooldownExpiry(id, "k"));
            provider.setCooldown(id, "k", 1);
            provider.removeCooldown(id, "k");
            assertTrue(provider.loadCooldowns(id, 0).isEmpty());
            provider.purgeExpiredCooldowns(0);
            assertEquals(-1, provider.getCharges(id, "i", "r"));
            provider.setCharges(id, "i", "r", 1);
            provider.createTables();
        });
        provider = null;
    }
}
