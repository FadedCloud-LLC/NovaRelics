package dev.aponder.novarelics.trigger.impl;

import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.support.Relics;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockDispenseArmorEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Trigger edge cases; in this package to reach package-private helpers. */
class TriggerEdgeTest extends PluginTestBase {

    private PlayerMock p;

    @BeforeEach
    void setUp() {
        installRelic("edge", Relics.probe("edge", 0, "EQUIP", "UNEQUIP"));
        p = player();
        messages(p);
    }

    private List<String> fired() {
        return messages(p).stream().filter(m -> m.startsWith("fired ")).map(m -> m.substring(6)).toList();
    }

    @ParameterizedTest(name = "\"{0}\" vs pattern \"{1}\" -> {2}")
    @CsvSource({
            "/home, home, true", "/home bed, /home, true", "/HOME, home, true", "/homes, home, false",
            "home, home, true", "/spawn, home, false", "/home, '', false", "/home, '   ', false"})
    void commandPatternMatching(String message, String pattern, boolean expected) {
        assertEquals(expected, CommandTrigger.matches(message, pattern));
    }

    @Test
    void nullPatternNeverMatches() {
        assertFalse(CommandTrigger.matches("/home", null));
    }

    @Test
    @DisplayName("COMMAND fires for relics in the off hand and armour too")
    void commandFromOffHandAndArmour() {
        installRelic("cmd", Relics.single("cmd", "COMMAND", "MESSAGE", "message: \"fired CMD\"", "command-pattern: home"));
        p.getInventory().setItemInOffHand(relic("cmd"));
        listener(CommandTrigger.class).onCommand(new PlayerCommandPreprocessEvent(p, "/home"));
        assertEquals(List.of("CMD"), fired());
        p.getInventory().setItemInOffHand(null);
        p.getInventory().setHelmet(relic("cmd"));
        listener(CommandTrigger.class).onCommand(new PlayerCommandPreprocessEvent(p, "/home bed"));
        assertEquals(List.of("CMD"), fired());
        listener(CommandTrigger.class).onCommand(new PlayerCommandPreprocessEvent(p, "/spawn"));
        assertTrue(fired().isEmpty());
    }

    @Test
    void hotbarSwitchBetweenNonRelicsFiresNothing() {
        p.getInventory().setItem(0, new ItemStack(Material.STONE));
        listener(EquipTrigger.class).onHeldChange(new PlayerItemHeldEvent(p, 0, 1));
        assertTrue(fired().isEmpty());
    }

    @Test
    @DisplayName("Dragging a relic onto an armour slot fires EQUIP after the change is applied")
    void dragIntoArmourSlot() {
        InventoryDragEvent drag = mock(InventoryDragEvent.class);
        when(drag.getWhoClicked()).thenReturn(p);
        listener(EquipTrigger.class).onArmorDrag(drag);
        p.getInventory().setChestplate(relic("edge"));   // what the server does with the drag
        server.getScheduler().performOneTick();
        assertEquals(List.of("EQUIP"), fired());
    }

    @Test
    @DisplayName("A dispenser putting a relic on a player fires EQUIP; on a mob nothing happens")
    void dispenserEquip() {
        Block b = world.getBlockAt(0, 5, 0);
        BlockDispenseArmorEvent toPlayer = new BlockDispenseArmorEvent(b, relic("edge"), p);
        listener(EquipTrigger.class).onDispenseArmor(toPlayer);
        p.getInventory().setHelmet(relic("edge"));
        server.getScheduler().performOneTick();
        assertEquals(List.of("EQUIP"), fired());

        var zombie = world.spawn(p.getLocation(), org.bukkit.entity.Zombie.class);
        listener(EquipTrigger.class).onDispenseArmor(new BlockDispenseArmorEvent(b, relic("edge"), zombie));
        server.getScheduler().performOneTick();
        assertTrue(fired().isEmpty());
    }

    @Test
    void removingArmourFiresUnequipAndQuittingBeforeTheDiffIsSafe() {
        p.getInventory().setBoots(relic("edge"));
        EquipTrigger t = listener(EquipTrigger.class);
        t.scheduleArmorDiff(p);
        t.scheduleArmorDiff(p);                // coalesced: one diff per tick
        p.getInventory().setBoots(null);
        server.getScheduler().performOneTick();
        assertEquals(List.of("UNEQUIP"), fired());

        p.getInventory().setBoots(relic("edge"));
        t.scheduleArmorDiff(p);
        p.disconnect();
        assertDoesNotThrow(() -> server.getScheduler().performOneTick());
    }

    @Test
    void rightClickWithEmptyHandSchedulesNothing() {
        var e = new org.bukkit.event.player.PlayerInteractEvent(p, org.bukkit.event.block.Action.RIGHT_CLICK_AIR,
                null, null, org.bukkit.block.BlockFace.SELF);
        listener(EquipTrigger.class).onRightClickEquip(e);
        p.getInventory().setHelmet(relic("edge"));
        server.getScheduler().performOneTick();
        assertTrue(fired().isEmpty(), "no item in hand: no diff was scheduled");
    }

    @Test
    @DisplayName("A relic's permission also gates PREVENT_DEATH")
    void preventDeathRespectsRelicPermission() {
        installRelic("guardian", """
                id: guardian
                material: STICK
                permission: novarelics.relic.guardian
                triggers:
                  PLAYER_DEATH:
                    - type: PREVENT_DEATH
                """);
        p.getInventory().setItemInMainHand(relic("guardian"));
        p.setHealth(2);
        EntityDamageEvent lethal = new EntityDamageEvent(p, EntityDamageEvent.DamageCause.FALL, 50);
        listener(EntityDamagedTrigger.class).onLethalDamage(lethal);
        assertFalse(lethal.isCancelled(), "a player without the relic permission must not be saved");

        p.addAttachment(plugin, "novarelics.relic.guardian", true);
        EntityDamageEvent lethal2 = new EntityDamageEvent(p, EntityDamageEvent.DamageCause.FALL, 50);
        listener(EntityDamagedTrigger.class).onLethalDamage(lethal2);
        assertTrue(lethal2.isCancelled());
    }
}
