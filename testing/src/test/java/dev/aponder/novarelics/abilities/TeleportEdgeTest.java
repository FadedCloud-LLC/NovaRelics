package dev.aponder.novarelics.abilities;

import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TeleportEdgeTest extends PluginTestBase {

    private PlayerMock p;

    @BeforeEach
    void setUp() {
        p = player();
        p.teleport(new Location(world, 0.5, 5, 0.5));
        messages(p);
    }

    private boolean run(Object... kv) {
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) params.put((String) kv[i], kv[i + 1]);
        return plugin.getAbilityRegistry().fire(new AbilityConfig("TELEPORT", params),
                new AbilityContext(p, new RelicDefinition("unit"), null, TriggerType.RIGHT_CLICK, null));
    }

    private void loadAround(int r) {
        for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) world.loadChunk(cx, cz);
    }

    @Test
    @DisplayName("With every nearby chunk unloaded, random teleport reports no target and stays put")
    void noLoadedChunksNoTarget() {
        Location before = p.getLocation().clone();
        assertFalse(run("radius", 2000, "min-radius", 1500));
        assertEquals(before.getBlockX(), p.getLocation().getBlockX());
        assertFalse(messages(p).isEmpty(), "the player is told why nothing happened");
    }

    @Test
    void unsafeModeUsesTheHighestBlock() {
        loadAround(3);
        assertTrue(run("radius", 30, "min-radius", 10, "safe", false));
        assertTrue(p.getLocation().getBlock().getType().isAir());
    }

    @Test
    void worldBorderIsRespected() {
        loadAround(3);
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(4);
        Location before = p.getLocation().clone();
        assertFalse(run("radius", 40, "min-radius", 20), "every candidate is outside the border");
        assertEquals(before.getBlockX(), p.getLocation().getBlockX());
    }

    @Test
    void unsafeGroundEverywhereGivesNoTarget() {
        loadAround(2);
        for (int x = -32; x < 32; x++) for (int z = -32; z < 32; z++) {
            int top = world.getHighestBlockYAt(x, z);
            world.getBlockAt(x, top, z).setType(Material.MAGMA_BLOCK);
        }
        assertFalse(run("radius", 20, "min-radius", 10));
    }

    @Test
    void bedSpawnIsUsedWhenSet() {
        Location bed = new Location(world, 12.5, 5, -7.5);
        p.setBedSpawnLocation(bed, true);
        assertTrue(run("mode", "BED_SPAWN"));
        assertEquals(12, p.getLocation().getBlockX());
        assertEquals(-8, p.getLocation().getBlockZ());
    }
}
