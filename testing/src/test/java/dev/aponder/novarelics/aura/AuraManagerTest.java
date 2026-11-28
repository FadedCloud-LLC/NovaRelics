package dev.aponder.novarelics.aura;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Which players and relics the aura task renders, and when. Every renderer is replaced by a
 * recorder so the manager's decisions are observable (the particle output itself is covered by
 * {@link AuraRendererTest}).
 */
class AuraManagerTest extends PluginTestBase {

    record Render(Player player, String relicType, long tick) { }

    private final List<Render> renders = new ArrayList<>();
    private PlayerMock p;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void recordRenders() throws Exception {
        installRelic("glowy", aura("glowy", "SPIRAL_EFFECT", 4, false));
        installRelic("held_only", aura("held_only", "FIRE_EFFECT", 4, true));
        installRelic("slow", aura("slow", "ICE_EFFECT", 20, false));
        Field f = AuraManager.class.getDeclaredField("renderers");
        f.setAccessible(true);
        Map<AuraType, AuraRenderer> map = (Map<AuraType, AuraRenderer>) f.get(plugin.getAuraManager());
        for (AuraType t : new ArrayList<>(map.keySet())) {
            String name = t.name();
            map.put(t, (player, origin, a, tick, pl) -> renders.add(new Render(player, name, tick)));
        }
        p = player();
        p.teleport(new Location(world, 0, 5, 0));
        world.loadChunk(0, 0);
    }

    private static String aura(String id, String type, int updateTicks, boolean onlyWhenHeld) {
        return "id: " + id + "\ndisplay-name: " + id + "\nmaterial: STICK\naura:\n  enabled: true\n  type: " + type
                + "\n  update-ticks: " + updateTicks + "\n  only-when-held: " + onlyWhenHeld + "\n";
    }

    private List<String> renderedTypes() {
        return renders.stream().map(Render::relicType).distinct().sorted().toList();
    }

    @Test
    void heldRelicRendersEveryPass() {
        p.getInventory().setItemInMainHand(relic("glowy"));
        server.getScheduler().performTicks(40);
        assertEquals(List.of("SPIRAL_EFFECT"), renderedTypes());
        assertEquals(10, renders.size(), "a 4-tick aura renders once per 4-tick pass");
        assertTrue(renders.stream().allMatch(r -> r.player() == p));
    }

    @Test
    void updateTicksAreHonoured() {
        p.getInventory().setItemInMainHand(relic("slow"));
        server.getScheduler().performTicks(80);
        assertEquals(4, renders.size(), "update-ticks 20 over 80 ticks");
    }

    @Test
    @DisplayName("only-when-held auras do not render from armour or the off hand")
    void onlyWhenHeld() {
        p.getInventory().setItemInOffHand(relic("held_only"));
        p.getInventory().setHelmet(relic("glowy"));
        server.getScheduler().performTicks(8);
        assertEquals(List.of("SPIRAL_EFFECT"), renderedTypes());
        renders.clear();
        p.getInventory().setItemInMainHand(relic("held_only"));
        server.getScheduler().performTicks(8);
        assertTrue(renderedTypes().contains("FIRE_EFFECT"));
    }

    @Test
    void nothingRendersWithoutAnAuraRelic() {
        p.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIAMOND));
        installRelic("plain", "id: plain\ndisplay-name: plain\nmaterial: STICK\n");
        p.getInventory().setItemInOffHand(relic("plain"));
        server.getScheduler().performTicks(20);
        assertTrue(renders.isEmpty());
    }

    @Test
    void disabledWorldsAndGlobalSwitch() {
        p.getInventory().setItemInMainHand(relic("glowy"));
        plugin.getConfigManager().getMainConfig().set("performance.aura-disabled-worlds", List.of("world"));
        server.getScheduler().performTicks(12);
        assertTrue(renders.isEmpty(), "aura rendered in a disabled world");

        plugin.getConfigManager().getMainConfig().set("performance.aura-disabled-worlds", List.of());
        plugin.getConfigManager().getMainConfig().set("aura.enabled", false);
        server.getScheduler().performTicks(12);
        assertTrue(renders.isEmpty(), "aura rendered while aura.enabled is false");
    }

    @Test
    void stopCancelsTheTask() {
        p.getInventory().setItemInMainHand(relic("glowy"));
        plugin.getAuraManager().stop();
        plugin.getAuraManager().stop();   // idempotent
        server.getScheduler().performTicks(12);
        assertTrue(renders.isEmpty());
        long before = plugin.getAuraManager().getTick();
        plugin.getAuraManager().start();
        server.getScheduler().performTicks(8);
        assertTrue(plugin.getAuraManager().getTick() > before);
        assertFalse(renders.isEmpty());
    }

    @Test
    void unknownAuraTypeFallsBackToCircle() {
        installRelic("odd", aura("odd", "NOT_A_TYPE", 4, false));
        p.getInventory().setItemInMainHand(relic("odd"));
        server.getScheduler().performTicks(8);
        assertFalse(renders.isEmpty());
        assertEquals(List.of("CUSTOM_PARTICLE_AURA"), renderedTypes(), "unknown types parse as CUSTOM_PARTICLE_AURA");
    }
}
