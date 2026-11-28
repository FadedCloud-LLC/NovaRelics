package dev.aponder.novarelics.abilities;

import dev.aponder.novarelics.ability.TemporaryEffects;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TemporaryEffectsTest extends PluginTestBase {

    private TemporaryEffects fx;
    private PlayerMock p;
    private NamespacedKey marker;

    @BeforeEach
    void setUp() {
        fx = plugin.getTemporaryEffects();
        p = player();
        p.setGameMode(GameMode.SURVIVAL);
        marker = new NamespacedKey(plugin, "temp_glow");
    }

    @Test
    void flightExpiresAndReuseExtendsTheWindow() {
        fx.grantFlight(p, 20);
        assertTrue(p.getAllowFlight());
        assertTrue(fx.hasTemporaryFlight(p));
        server.getScheduler().performTicks(15);
        fx.grantFlight(p, 20);          // re-use: the first task is cancelled
        server.getScheduler().performTicks(10);
        assertTrue(p.getAllowFlight(), "the earlier timer must not revoke the extended flight");
        server.getScheduler().performTicks(11);
        assertFalse(p.getAllowFlight());
        assertFalse(fx.hasTemporaryFlight(p));
    }

    @Test
    void creativePlayersKeepFlightOnRevert() {
        fx.grantFlight(p, 5);
        p.setGameMode(GameMode.CREATIVE);
        p.setAllowFlight(true);
        server.getScheduler().performTicks(6);
        assertTrue(p.getAllowFlight());
    }

    @Test
    @DisplayName("NR-041 temporary flight is revoked when the player logs out")
    void flightRevokedOnQuit() {
        fx.grantFlight(p, 20 * 60);
        server.getPluginManager().callEvent(new PlayerQuitEvent(p, "bye"));
        assertFalse(p.getAllowFlight(), "logged out with flight still granted");
        assertFalse(fx.hasTemporaryFlight(p));
    }

    @Test
    @DisplayName("NR-041 temporary glow on a player is cleared when they log out")
    void playerGlowClearedOnQuit() {
        fx.glow(p, 20 * 60);
        server.getPluginManager().callEvent(new PlayerQuitEvent(p, "bye"));
        assertFalse(p.isGlowing());
        assertFalse(p.getPersistentDataContainer().has(marker, PersistentDataType.BYTE));
    }

    @Test
    void glowReapplyExtendsAndForeignGlowIsLeftAlone() {
        Zombie z = world.spawn(new Location(world, 0, 5, 0), Zombie.class);
        fx.glow(z, 20);
        server.getScheduler().performTicks(15);
        fx.glow(z, 20);
        server.getScheduler().performTicks(10);
        assertTrue(z.isGlowing());
        server.getScheduler().performTicks(11);
        assertFalse(z.isGlowing());
        assertFalse(z.getPersistentDataContainer().has(marker, PersistentDataType.BYTE));

        Zombie already = world.spawn(new Location(world, 2, 5, 0), Zombie.class);
        already.setGlowing(true);       // e.g. a spectral arrow or another plugin
        fx.glow(already, 5);
        server.getScheduler().performTicks(6);
        assertTrue(already.isGlowing(), "glow that was not ours must not be removed");
    }

    @Test
    @DisplayName("NR-040 an entity that unloaded while glowing is cleared when it loads again")
    void glowClearedOnEntityLoad() {
        Zombie z = world.spawn(new Location(world, 0, 5, 0), Zombie.class);
        // simulate a chunk that was saved while the glow was active
        z.setGlowing(true);
        z.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        server.getPluginManager().callEvent(new EntitiesLoadEvent(world.getChunkAt(0, 0), List.of(z)));
        assertFalse(z.isGlowing());
        assertFalse(z.getPersistentDataContainer().has(marker, PersistentDataType.BYTE));
    }

    @Test
    @DisplayName("NR-040 a chunk reload during the timer replaces the entity object; the timer still clears the glow")
    void glowClearedAfterEntityObjectWasReplaced() {
        Zombie live = world.spawn(new Location(world, 0, 5, 0), Zombie.class);
        // The object glow() was given: same UUID, but it went stale when its chunk unloaded.
        org.bukkit.entity.Entity stale = org.mockito.Mockito.mock(org.bukkit.entity.Entity.class);
        org.mockito.Mockito.when(stale.getUniqueId()).thenReturn(live.getUniqueId());
        org.mockito.Mockito.when(stale.getPersistentDataContainer()).thenReturn(live.getPersistentDataContainer());
        org.mockito.Mockito.when(stale.isValid()).thenReturn(true);
        fx.glow(stale, 20);
        live.setGlowing(true);                       // the reloaded entity carries the saved flag
        org.mockito.Mockito.when(stale.isValid()).thenReturn(false);
        server.getScheduler().performTicks(21);
        assertFalse(live.isGlowing(), "the timer skipped the reloaded entity and it glows forever");
        assertFalse(live.getPersistentDataContainer().has(marker, PersistentDataType.BYTE));
    }

    @Test
    void activeGlowIsNotClearedByAnEntityLoad() {
        Zombie z = world.spawn(new Location(world, 0, 5, 0), Zombie.class);
        fx.glow(z, 100);
        server.getPluginManager().callEvent(new EntitiesLoadEvent(world.getChunkAt(0, 0), List.of(z)));
        assertTrue(z.isGlowing());
    }

    @Test
    @DisplayName("NR-040 a player who logged out glowing (crash) is cleared on join")
    void glowClearedOnJoin() {
        p.setGlowing(true);
        p.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        server.getPluginManager().callEvent(new PlayerJoinEvent(p, "hi"));
        assertFalse(p.isGlowing());
    }

    @Test
    void websExpireAndAReplacedBlockIsKept() {
        Location a = new Location(world, 5, 5, 5), b = new Location(world, 6, 5, 5);
        a.getBlock().setType(Material.COBWEB);
        b.getBlock().setType(Material.COBWEB);
        fx.expireWeb(a, 10);
        fx.expireWeb(a, 20);            // re-placing restarts the timer
        fx.expireWeb(b, 10);
        b.getBlock().setType(Material.STONE);   // someone built there meanwhile
        server.getScheduler().performTicks(11);
        assertEquals(Material.COBWEB, a.getBlock().getType());
        assertEquals(Material.STONE, b.getBlock().getType());
        server.getScheduler().performTicks(10);
        assertEquals(Material.AIR, a.getBlock().getType());
    }

    @Test
    void revertAllUndoesEverything() {
        Zombie z = world.spawn(new Location(world, 0, 5, 0), Zombie.class);
        Location web = new Location(world, 5, 5, 5);
        web.getBlock().setType(Material.COBWEB);
        fx.grantFlight(p, 1000);
        fx.glow(z, 1000);
        fx.expireWeb(web, 1000);
        fx.revertAll();
        assertFalse(p.getAllowFlight());
        assertFalse(z.isGlowing());
        assertEquals(Material.AIR, web.getBlock().getType());
        assertFalse(fx.hasTemporaryFlight(p));
    }
}
