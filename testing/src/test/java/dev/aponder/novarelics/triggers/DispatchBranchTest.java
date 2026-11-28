package dev.aponder.novarelics.triggers;

import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.support.Relics;
import dev.aponder.novarelics.trigger.TriggerType;
import dev.aponder.novarelics.trigger.impl.AnvilTrigger;
import dev.aponder.novarelics.trigger.impl.EquipTrigger;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Dispatch decisions: permissions, failing abilities, relics without the trigger. */
class DispatchBranchTest extends PluginTestBase {

    private PlayerMock p;

    @BeforeEach
    void setUp() {
        p = player();
        messages(p);
    }

    private List<String> fired() {
        return messages(p).stream().filter(m -> m.startsWith("fired ")).map(m -> m.substring(6)).toList();
    }

    @Test
    @DisplayName("A relic permission blocks dispatch until granted")
    void relicPermission() {
        installRelic("locked", Relics.probe("locked", 0, "RIGHT_CLICK") + "permission: novarelics.relic.locked\n");
        var relic = plugin.getRelicManager().getRelic("locked");
        plugin.getTriggerManager().dispatch(p, relic("locked"), relic, TriggerType.RIGHT_CLICK, null);
        assertTrue(fired().isEmpty());
        p.addAttachment(plugin, "novarelics.relic.locked", true);
        plugin.getTriggerManager().dispatch(p, relic("locked"), relic, TriggerType.RIGHT_CLICK, null);
        assertEquals(List.of("RIGHT_CLICK"), fired());
    }

    @Test
    @DisplayName("No cooldown starts when every ability failed")
    void failedAbilitiesDoNotStartTheCooldown() {
        installRelic("dud", Relics.single("dud", "RIGHT_CLICK", "SPAWN_ENTITY", "type: NOT_A_MOB") + "cooldown:\n  duration: 60\n");
        var relic = plugin.getRelicManager().getRelic("dud");
        plugin.getTriggerManager().dispatch(p, relic("dud"), relic, TriggerType.RIGHT_CLICK, null);
        assertFalse(plugin.getCooldownManager().isOnCooldown(p, relic));
    }

    @Test
    void dispatchForATriggerTheRelicDoesNotHaveDoesNothing() {
        installRelic("narrow", Relics.probe("narrow", 0, "RIGHT_CLICK"));
        var relic = plugin.getRelicManager().getRelic("narrow");
        plugin.getTriggerManager().dispatch(p, relic("narrow"), relic, TriggerType.LEFT_CLICK, null);
        assertFalse(plugin.getTriggerManager().dispatchPrepare(p, relic("narrow"), relic, TriggerType.ANVIL, null));
        assertTrue(fired().isEmpty());
    }

    @Test
    void anvilIgnoresRelicsWithoutTheAnvilTriggerAndNonPlayers() {
        installRelic("plain", Relics.probe("plain", 0, "RIGHT_CLICK"));
        ItemStack plain = relic("plain");
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getType()).thenReturn(InventoryType.ANVIL);
        when(inv.getItem(1)).thenReturn(plain);
        when(inv.getItem(2)).thenReturn(new ItemStack(Material.IRON_SWORD));

        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(p);
        when(click.getInventory()).thenReturn(inv);
        when(click.getRawSlot()).thenReturn(2);
        listener(AnvilTrigger.class).onClick(click);

        InventoryClickEvent npc = mock(InventoryClickEvent.class);
        when(npc.getWhoClicked()).thenReturn(mock(HumanEntity.class));
        listener(AnvilTrigger.class).onClick(npc);

        PrepareAnvilEvent prep = mock(PrepareAnvilEvent.class);
        when(prep.getInventory()).thenReturn(inv);
        when(prep.getViewers()).thenReturn(List.of(mock(HumanEntity.class)));
        listener(AnvilTrigger.class).onPrepare(prep);
        when(prep.getViewers()).thenReturn(List.of(p));
        listener(AnvilTrigger.class).onPrepare(prep);
        verify(prep, never()).setResult(any());
        assertTrue(fired().isEmpty());
    }

    @Test
    void hotbarRelicsWithoutEquipTriggersFireNothing() {
        installRelic("plain", Relics.probe("plain", 0, "RIGHT_CLICK"));
        p.getInventory().setItem(0, relic("plain"));
        p.getInventory().setItem(1, relic("plain"));
        listener(EquipTrigger.class).onHeldChange(new PlayerItemHeldEvent(p, 0, 1));
        assertTrue(fired().isEmpty());
    }

    @Test
    void nonPlayerInventoryActionsScheduleNothing() {
        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(mock(HumanEntity.class));
        assertDoesNotThrow(() -> listener(EquipTrigger.class).onArmorChange(click));
        var drag = mock(org.bukkit.event.inventory.InventoryDragEvent.class);
        when(drag.getWhoClicked()).thenReturn(mock(HumanEntity.class));
        assertDoesNotThrow(() -> listener(EquipTrigger.class).onArmorDrag(drag));
        server.getScheduler().performOneTick();
    }

    @Test
    @DisplayName("Swapping armour relic A for relic B fires UNEQUIP A and EQUIP B")
    void armourSwap() {
        installRelic("a", Relics.probe("a", 0, "EQUIP", "UNEQUIP"));
        installRelic("b", Relics.single("b", "EQUIP", "MESSAGE", "message: \"fired EQUIP_B\""));
        p.getInventory().setHelmet(relic("a"));
        InventoryClickEvent click = mock(InventoryClickEvent.class);
        when(click.getWhoClicked()).thenReturn(p);
        listener(EquipTrigger.class).onArmorChange(click);
        p.getInventory().setHelmet(relic("b"));
        server.getScheduler().performOneTick();
        assertEquals(List.of("UNEQUIP", "EQUIP_B"), fired());
    }
}
