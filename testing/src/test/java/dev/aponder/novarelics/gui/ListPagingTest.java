package dev.aponder.novarelics.gui;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.nio.file.Files;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The relic list with more relics than fit on one page. */
class ListPagingTest extends PluginTestBase {

    private PlayerMock admin;

    @BeforeEach
    void manyRelics() throws Exception {
        File dir = plugin.getConfigManager().getRelicsFolder();
        for (int i = 0; i < 60; i++) {
            Files.writeString(new File(dir, "bulk_" + i + ".yml").toPath(), "id: bulk_" + i + "\nmaterial: STICK\n");
        }
        plugin.reload();
        admin = op();
        server.dispatchCommand(admin, "nr editor");
    }

    private InventoryView view() { return admin.getOpenInventory(); }

    private RelicListGui gui() { return (RelicListGui) view().getTopInventory().getHolder(); }

    @Test
    void firstPageHasOnlyANextButton() {
        ItemStack prev = view().getTopInventory().getItem(45);
        assertTrue(prev == null || prev.getType() != Material.ARROW, "no previous page on page 0");
        assertEquals(Material.ARROW, view().getTopInventory().getItem(53).getType());
    }

    @Test
    void nextThenPreviousPage() {
        ItemStack firstOnPage0 = view().getTopInventory().getItem(0);
        admin.simulateInventoryClick(view(), ClickType.LEFT, 53);
        server.getScheduler().performOneTick();
        assertEquals(Material.ARROW, view().getTopInventory().getItem(45).getType(), "page 1 has a previous button");
        assertNotEquals(relicId(firstOnPage0), relicId(view().getTopInventory().getItem(0)));

        admin.simulateInventoryClick(view(), ClickType.LEFT, 45);
        server.getScheduler().performOneTick();
        assertEquals(relicId(firstOnPage0), relicId(view().getTopInventory().getItem(0)));
    }

    @Test
    void clickingAnEmptySlotOnTheLastPageDoesNothing() {
        admin.simulateInventoryClick(view(), ClickType.LEFT, 53);
        server.getScheduler().performOneTick();
        RelicListGui last = gui();
        admin.simulateInventoryClick(view(), ClickType.LEFT, 44);   // beyond the last relic
        server.getScheduler().performOneTick();
        assertSame(last, gui());
    }

    @Test
    void dragOutsideTheGuiIsAllowed() {
        InventoryDragEvent bottomOnly = new InventoryDragEvent(view(), null, new ItemStack(Material.DIAMOND, 2), false,
                Map.of(60, new ItemStack(Material.DIAMOND, 1), 61, new ItemStack(Material.DIAMOND, 1)));
        server.getPluginManager().callEvent(bottomOnly);
        assertFalse(bottomOnly.isCancelled(), "dragging inside the player's own inventory must still work");
    }
}
