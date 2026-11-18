package dev.aponder.novarelics.ability.impl;

import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** NR-006, NR-013, NR-014. */
class SafetyTest extends PluginTestBase {

    private void column(World w, int x, int z, int from, int to, Material m) {
        for (int y = from; y <= to; y++) w.getBlockAt(x, y, z).setType(m);
    }

    @Test
    @DisplayName("NR-013 random teleport in the Nether stays below the bedrock roof")
    void netherSafeYIsBelowRoof() {
        World nether = server.createWorld(new WorldCreator("nether").environment(World.Environment.NETHER));
        column(nether, 0, 0, 0, 59, Material.NETHERRACK);
        column(nether, 0, 0, 60, 126, Material.AIR);
        nether.getBlockAt(0, 127, 0).setType(Material.BEDROCK);
        assertEquals(Integer.valueOf(60), TeleportAbility.safeStandingY(nether, 0, 0));
    }

    @Test
    void netherColumnWithoutFloorIsRejected() {
        World nether = server.createWorld(new WorldCreator("nether2").environment(World.Environment.NETHER));
        column(nether, 5, 5, nether.getMinHeight(), 126, Material.AIR);
        nether.getBlockAt(5, 127, 5).setType(Material.BEDROCK);
        assertNull(TeleportAbility.safeStandingY(nether, 5, 5));
    }

    @Test
    void hazardousGroundIsRejected() {
        world.getBlockAt(3, 10, 3).setType(Material.MAGMA_BLOCK);
        assertFalse(TeleportAbility.isSafe(world, 3, 11, 3));
        world.getBlockAt(3, 10, 3).setType(Material.STONE);
        assertTrue(TeleportAbility.isSafe(world, 3, 11, 3));
    }

    private Player strikerAimingAt(LivingEntity target) {
        World rayWorld = mock(World.class);
        when(rayWorld.rayTrace(any(), any(), anyDouble(), any(), anyBoolean(), anyDouble(), any()))
                .thenReturn(new org.bukkit.util.RayTraceResult(target.getLocation().toVector(), target));
        Player striker = mock(Player.class);
        when(striker.getWorld()).thenReturn(rayWorld);
        when(striker.getEyeLocation()).thenReturn(new Location(world, 0.5, 6.6, 0.5, -90, 0));
        return striker;
    }

    @Test
    @DisplayName("NR-014 Phantom Strike refuses to teleport into a wall")
    void phantomStrikeDoesNotPhaseIntoWalls() {
        LivingEntity z = (LivingEntity) world.spawnEntity(new Location(world, 20.5, 5, 0.5, 90, 0), EntityType.ZOMBIE);
        // Facing yaw 90 (west), "behind" is +X: fill that space with stone
        column(world, 22, 0, 4, 8, Material.STONE);
        column(world, 21, 0, 4, 8, Material.STONE);
        Player striker = strikerAimingAt(z);
        AbilityContext ctx = new AbilityContext(striker, new RelicDefinition("t"), null, TriggerType.SHIFT_RIGHT_CLICK, null);
        assertFalse(plugin.getAbilityRegistry().fire(new AbilityConfig("PHANTOM_STRIKE", Map.of("offset", 1.5)), ctx));
        verify(striker, never()).teleport(any(Location.class));
    }

    @Test
    @DisplayName("NR-006 Full Repair never sets a 0 anvil cost (vanilla would refuse the pickup)")
    void anvilCostIsAtLeastOne() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        Damageable d = (Damageable) sword.getItemMeta();
        d.setDamage(100);
        sword.setItemMeta(d);
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getItem(0)).thenReturn(sword);
        PrepareAnvilEvent event = mock(PrepareAnvilEvent.class);
        when(event.getInventory()).thenReturn(inv);
        AbilityContext ctx = new AbilityContext(player(), new RelicDefinition("t"), null, TriggerType.ANVIL, event);
        assertTrue(plugin.getAbilityRegistry().firePrepare(new AbilityConfig("FULL_REPAIR", Map.of("xp-cost", 0)), ctx));
        verify(inv).setRepairCost(1);
    }
}
