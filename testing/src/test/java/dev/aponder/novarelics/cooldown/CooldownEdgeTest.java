package dev.aponder.novarelics.cooldown;

import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CooldownEdgeTest extends PluginTestBase {

    private CooldownManager cd;
    private PlayerMock p;

    @BeforeEach
    void setUp() {
        cd = plugin.getCooldownManager();
        p = player();
    }

    private static RelicDefinition relic(String id, long seconds, String sharedKey) {
        RelicDefinition r = new RelicDefinition(id);
        r.setCooldownSeconds(seconds);
        if (sharedKey != null) r.setCooldownSharedKey(sharedKey);
        return r;
    }

    @Test
    @DisplayName("Relics with the same shared-key share one cooldown")
    void sharedKey() {
        RelicDefinition a = relic("a", 30, "fire"), b = relic("b", 30, "fire"), c = relic("c", 30, null);
        cd.applyCooldown(p, a);
        assertTrue(cd.isOnCooldown(p, b));
        assertFalse(cd.isOnCooldown(p, c));
        cd.clearCooldown(p, b);
        assertFalse(cd.isOnCooldown(p, a));
    }

    @Test
    void zeroCooldownIsNeverApplied() {
        RelicDefinition r = relic("free", 0, null);
        cd.applyCooldown(p, r);
        assertFalse(cd.isOnCooldown(p, r));
        assertEquals(0, cd.getRemainingSeconds(p, r));
    }

    @Test
    void reduceOnlyWhenActiveAndClamped() {
        RelicDefinition r = relic("r", 100, null);
        assertFalse(cd.reduce(p, r, 50), "nothing to reduce");
        cd.applyCooldown(p, r);
        assertTrue(cd.reduce(p, r, 50));
        long left = cd.getRemainingSeconds(p, r);
        assertTrue(left >= 48 && left <= 50, "left " + left);
        assertTrue(cd.reduce(p, r, 250), "over 100% clamps to zero");
        assertFalse(cd.isOnCooldown(p, r));
        cd.applyCooldown(p, r);
        assertTrue(cd.reduce(p, r, -20), "negative percent never extends");
        assertTrue(cd.getRemainingSeconds(p, r) <= 100);
    }

    @Test
    void loadIgnoresEmptyAndMergesPersisted() {
        RelicDefinition r = relic("persisted", 60, null);
        cd.load(p.getUniqueId(), null);
        cd.load(p.getUniqueId(), Map.of());
        assertFalse(cd.isOnCooldown(p, r));
        cd.load(p.getUniqueId(), Map.of("relic:persisted", System.currentTimeMillis() + 30_000));
        assertTrue(cd.isOnCooldown(p, r));
    }

    @Test
    void notificationsCanBeDisabled() {
        RelicDefinition r = relic("quiet", 30, null);
        cd.applyCooldown(p, r);
        plugin.getConfigManager().getMainConfig().set("cooldown.notify-on-cooldown", false);
        messages(p);
        cd.notifyPlayer(p, r);
        assertTrue(messages(p).isEmpty());
    }

    @Test
    void pruneDropsExpiredEntriesAndKeepsActiveOnes() {
        RelicDefinition live = relic("live", 60, null), dead = relic("dead", 60, null);
        cd.load(p.getUniqueId(), Map.of("relic:dead", System.currentTimeMillis() - 1, "relic:live",
                System.currentTimeMillis() + 60_000));
        cd.notifyPlayer(p, live);
        cd.pruneExpired(p.getUniqueId());
        assertTrue(cd.isOnCooldown(p, live));
        assertFalse(cd.isOnCooldown(p, dead));
        cd.clearCooldown(p, live);
        cd.pruneExpired(p.getUniqueId());           // empty map is removed entirely
        cd.pruneExpired(java.util.UUID.randomUUID()); // unknown player: no-op
        assertFalse(cd.isOnCooldown(p, live));
    }
}
