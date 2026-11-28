package dev.aponder.novarelics.gui;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EditorBranchTest extends PluginTestBase {

    private PlayerMock admin;
    private RelicEditorGui editor;

    @BeforeEach
    void open() {
        installRelic("odd", "id: odd\nmaterial: STICK\nrarity: not_a_rarity\n");
        admin = op();
        server.dispatchCommand(admin, "nr editor odd");
        editor = (RelicEditorGui) view().getTopInventory().getHolder();
    }

    private InventoryView view() { return admin.getOpenInventory(); }

    @Test
    @DisplayName("An unknown rarity cycles to the first configured one")
    void unknownRarityCyclesToFirst() {
        admin.simulateInventoryClick(view(), ClickType.LEFT, 16);
        assertTrue(plugin.getRarityManager().getRarities().stream()
                .anyMatch(r -> r.getId().equalsIgnoreCase(plugin.getRelicManager().getRelic("odd").getRarity())));
    }

    @Test
    void togglesFlipBothWays() {
        boolean glow = plugin.getRelicManager().getRelic("odd").isGlow();
        admin.simulateInventoryClick(view(), ClickType.LEFT, 34);
        admin.simulateInventoryClick(view(), ClickType.LEFT, 34);
        assertEquals(glow, plugin.getRelicManager().getRelic("odd").isGlow());
        boolean aura = plugin.getRelicManager().getRelic("odd").getAura().isEnabled();
        admin.simulateInventoryClick(view(), ClickType.LEFT, 32);
        admin.simulateInventoryClick(view(), ClickType.LEFT, 32);
        assertEquals(aura, plugin.getRelicManager().getRelic("odd").getAura().isEnabled());
    }

    @Test
    void fillerSlotsDoNothingButAreCancelled() {
        String before = plugin.getRelicManager().getRelic("odd").getRarity();
        var e = admin.simulateInventoryClick(view(), ClickType.LEFT, 0);
        assertTrue(e.isCancelled());
        assertEquals(before, plugin.getRelicManager().getRelic("odd").getRarity());
        assertSame(editor, view().getTopInventory().getHolder());
    }

    @Test
    void eventsForOtherInventoriesOrNonPlayersAreIgnored() {
        InventoryClickEvent other = mock(InventoryClickEvent.class);
        when(other.getInventory()).thenReturn(mock(Inventory.class));
        editor.onClick(other);
        verify(other, never()).setCancelled(true);

        InventoryClickEvent byNpc = mock(InventoryClickEvent.class);
        when(byNpc.getInventory()).thenReturn(editor.getInventory());
        when(byNpc.getWhoClicked()).thenReturn(mock(HumanEntity.class));
        when(byNpc.getRawSlot()).thenReturn(16);
        String before = plugin.getRelicManager().getRelic("odd").getRarity();
        editor.onClick(byNpc);
        verify(byNpc).setCancelled(true);
        assertEquals(before, plugin.getRelicManager().getRelic("odd").getRarity(), "a non-player cannot edit");
    }

    @Test
    @DisplayName("NR-032 dragging into the editor is cancelled; dragging in the player's own inventory is not")
    void dragRules() {
        InventoryDragEvent into = new InventoryDragEvent(view(), null, new ItemStack(Material.DIAMOND, 2), false,
                Map.of(10, new ItemStack(Material.DIAMOND), 60, new ItemStack(Material.DIAMOND)));
        server.getPluginManager().callEvent(into);
        assertTrue(into.isCancelled());
        InventoryDragEvent own = new InventoryDragEvent(view(), null, new ItemStack(Material.DIAMOND, 2), false,
                Map.of(60, new ItemStack(Material.DIAMOND), 61, new ItemStack(Material.DIAMOND)));
        server.getPluginManager().callEvent(own);
        assertFalse(own.isCancelled());

        InventoryDragEvent elsewhere = mock(InventoryDragEvent.class);
        when(elsewhere.getInventory()).thenReturn(mock(Inventory.class));
        editor.onDrag(elsewhere);
        verify(elsewhere, never()).setCancelled(true);
    }

    @Test
    void closingAnotherInventoryKeepsTheEditorListening() {
        var close = mock(org.bukkit.event.inventory.InventoryCloseEvent.class);
        when(close.getInventory()).thenReturn(mock(Inventory.class));
        int before = org.bukkit.event.HandlerList.getRegisteredListeners(plugin).size();
        editor.onClose(close);
        assertEquals(before, org.bukkit.event.HandlerList.getRegisteredListeners(plugin).size());
    }
}
