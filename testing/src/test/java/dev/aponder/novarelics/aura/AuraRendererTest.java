package dev.aponder.novarelics.aura;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Every registered aura renderer, driven against a Mockito world with one viewer inside and one
 * outside the render distance. Each captured {@code spawnParticle} call is checked against
 * {@link Particle#getDataType()}: a real server throws {@code IllegalArgumentException} when the
 * data object does not match, which MockBukkit does not check.
 */
class AuraRendererTest extends PluginTestBase {

    record Spawn(Player viewer, Particle particle, Object data) { }

    private final List<Spawn> spawns = new ArrayList<>();
    private Player near, far;
    private Location origin;
    /** Strong reference: Location only holds its world weakly, so a local mock can be collected mid-test. */
    private World w;

    @BeforeEach
    void world() {
        w = mock(World.class);
        origin = new Location(w, 0, 64, 0);
        near = viewer(origin.clone().add(3, 0, 0));
        far = viewer(origin.clone().add(500, 0, 0));
        when(w.getPlayers()).thenReturn(List.of(near, far));
    }

    private Player viewer(Location at) {
        return mock(Player.class, inv -> {
            switch (inv.getMethod().getName()) {
                case "getLocation": return at.clone();
                case "spawnParticle": {
                    Object[] a = inv.getArguments();
                    // (Particle, Location, count, dx, dy, dz, speed[, data])
                    spawns.add(new Spawn((Player) inv.getMock(), (Particle) a[0], a.length > 7 ? a[7] : null));
                    return null;
                }
                default: return RETURNS_DEFAULTS.answer(inv);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Map<AuraType, AuraRenderer> renderers() throws Exception {
        Field f = AuraManager.class.getDeclaredField("renderers");
        f.setAccessible(true);
        return (Map<AuraType, AuraRenderer>) f.get(plugin.getAuraManager());
    }

    private static AuraDefinition aura(AuraType type, String particle) {
        AuraDefinition a = new AuraDefinition();
        a.setType(type);
        a.setParticle(particle);
        a.setRadius(1.0);
        a.setSpeed(0.05);
        a.setAmount(40);
        a.setDustSize(1.0f);
        return a;
    }

    private void renderTicks(AuraRenderer r, AuraDefinition a) {
        for (long tick = 0; tick < 40; tick++) r.render(near, origin, a, tick, plugin);
    }

    private void assertWellFormed(String label) {
        assertFalse(spawns.isEmpty(), label + ": nothing was spawned");
        for (Spawn s : spawns) {
            assertSame(near, s.viewer(), label + ": a viewer outside render distance received " + s.particle());
            Class<?> type = s.particle().getDataType();
            if (type == Void.class) {
                assertNull(s.data(), label + ": " + s.particle() + " takes no data but got " + s.data());
            } else {
                assertNotNull(s.data(), label + ": " + s.particle() + " requires " + type.getSimpleName());
                assertTrue(type.isInstance(s.data()),
                        label + ": " + s.particle() + " requires " + type.getSimpleName() + " but got " + s.data().getClass().getSimpleName());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"FLAME", "DUST", "DUST_COLOR_TRANSITION", "ENTITY_EFFECT", "REDSTONE", "BLOCK", "NOT_A_PARTICLE"})
    @DisplayName("Every renderer spawns well-formed particles, only for viewers in range")
    void everyRendererSpawnsValidParticles(String particle) throws Exception {
        Map<AuraType, AuraRenderer> all = renderers();
        assertEquals(16, all.size(), "14 styles plus the CUSTOM / CUSTOM_PARTICLE_AURA fallbacks");
        for (Map.Entry<AuraType, AuraRenderer> e : all.entrySet()) {
            spawns.clear();
            renderTicks(e.getValue(), aura(e.getKey(), particle));
            assertWellFormed(e.getKey() + "/" + particle);
        }
    }

    @ParameterizedTest
    @EnumSource(value = AuraType.class, names = {"SPIRAL_EFFECT", "DOUBLE_SPIRAL_EFFECT", "CIRCLE_EFFECT",
            "GROUND_RING", "PULSE_EFFECT", "ICE_EFFECT", "SHADOW_EFFECT"})
    @DisplayName("A configured dust colour is used")
    void configuredDustColourIsUsed(AuraType type) throws Exception {
        AuraDefinition a = aura(type, "DUST");
        a.setColor("#FF0000");
        renderTicks(renderers().get(type), a);
        assertWellFormed(type.name());
        assertTrue(spawns.stream().anyMatch(s -> s.data() instanceof Particle.DustOptions d
                && d.getColor().asRGB() == 0xFF0000), type + " ignored the configured colour");
    }

    @ParameterizedTest
    @EnumSource(value = AuraType.class, names = {"SPIRAL_EFFECT", "DOUBLE_SPIRAL_EFFECT", "CIRCLE_EFFECT",
            "GROUND_RING", "PULSE_EFFECT"})
    @DisplayName("NR-037 a configured colour transition is used by every ring/spiral style")
    void configuredTransitionIsUsed(AuraType type) throws Exception {
        AuraDefinition a = aura(type, "DUST_COLOR_TRANSITION");
        a.setFromColor("#00FF00");
        a.setToColor("#0000FF");
        renderTicks(renderers().get(type), a);
        assertWellFormed(type.name());
        assertTrue(spawns.stream().anyMatch(s -> s.data() instanceof Particle.DustTransition d
                && d.getColor().asRGB() == 0x00FF00 && d.getToColor().asRGB() == 0x0000FF),
                type + " ignored the configured transition");
    }

    @ParameterizedTest
    @EnumSource(value = AuraType.class, names = {"SPIRAL_EFFECT", "CIRCLE_EFFECT", "MAGIC_EFFECT", "FIRE_EFFECT"})
    @DisplayName("The particle count per frame is capped regardless of the configured amount")
    void amountIsCapped(AuraType type) throws Exception {
        AuraDefinition a = aura(type, "FLAME");
        a.setAmount(10_000);
        renderers().get(type).render(near, origin, a, 0, plugin);
        assertTrue(spawns.size() <= 64, type + " spawned " + spawns.size() + " particles in one frame");
    }

    @org.junit.jupiter.api.Test
    @DisplayName("Rendering into a location without a world is a no-op")
    void noWorldNoOp() throws Exception {
        Location nowhere = new Location(null, 0, 0, 0);
        for (AuraRenderer r : renderers().values()) {
            assertDoesNotThrow(() -> r.render(near, nowhere, aura(AuraType.SPIRAL_EFFECT, "FLAME"), 1, plugin));
        }
        assertTrue(spawns.isEmpty());
    }
}
