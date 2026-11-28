package dev.aponder.novarelics.hook;

import dev.aponder.novarelics.support.PluginTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.*;

/** The %novarelics_*% placeholders, evaluated directly (PlaceholderAPI itself is not running). */
class PlaceholderExpansionTest extends PluginTestBase {

    private NovaRelicsExpansion exp;
    private PlayerMock p;

    @BeforeEach
    void setUp() {
        exp = new NovaRelicsExpansion(plugin);
        p = player();
    }

    @Test
    void metadata() {
        assertEquals("novarelics", exp.getIdentifier());
        assertFalse(exp.getAuthor().isBlank());
        assertEquals(plugin.getDescription().getVersion(), exp.getVersion());
        assertTrue(exp.persist(), "must survive /papi reload");
    }

    @Test
    void countsAndDiscovery() {
        assertEquals(String.valueOf(plugin.getRelicManager().getCount()), exp.onPlaceholderRequest(p, "relic_count"));
        assertEquals("0", exp.onPlaceholderRequest(p, "discovered"));
        server.dispatchCommand(server.getConsoleSender(), "nr give " + p.getName() + " teleport_crystal");
        assertEquals("1", exp.onPlaceholderRequest(p, "DISCOVERED"), "params are case-insensitive");
    }

    @Test
    @DisplayName("NR-039 the equipped relic name is legacy text, not raw MiniMessage tags")
    void equippedAndRarity() {
        assertEquals("None", exp.onPlaceholderRequest(p, "equipped"));
        assertEquals("None", exp.onPlaceholderRequest(p, "rarity"));
        p.getInventory().setItemInMainHand(relic("teleport_crystal"));
        String name = exp.onPlaceholderRequest(p, "equipped");
        assertFalse(name.contains("<"), "raw MiniMessage leaked into a placeholder: " + name);
        assertFalse(name.isBlank());
        assertEquals(plugin.getRelicManager().getRelic("teleport_crystal").getRarity(), exp.onPlaceholderRequest(p, "rarity"));
    }

    @Test
    void cooldownPlaceholder() {
        assertEquals("0", exp.onPlaceholderRequest(p, "cooldown_teleport_crystal"));
        assertEquals("0", exp.onPlaceholderRequest(p, "cooldown_not_a_relic"));
        var relic = plugin.getRelicManager().getRelic("teleport_crystal");
        plugin.getCooldownManager().applyCooldown(p, relic);
        long left = Long.parseLong(exp.onPlaceholderRequest(p, "cooldown_teleport_crystal"));
        assertTrue(left > 0 && left <= relic.getCooldownSeconds(), "remaining " + left);
    }

    @Test
    void unknownAndOfflineRequests() {
        assertNull(exp.onPlaceholderRequest(p, "nonsense"), "unknown params return null so PAPI leaves them as-is");
        assertEquals("", exp.onPlaceholderRequest(null, "relic_count"));
    }
}
