package dev.aponder.novarelics.gui;

import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.InventoryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The relic editor's chat-input and button flows, checked in memory and on disk. */
class EditorFlowTest extends PluginTestBase {

    private static final String ID = "ore_charm";
    private PlayerMock admin;

    @BeforeEach
    void openEditor() {
        admin = op();
        server.dispatchCommand(admin, "nr editor " + ID);
        assertInstanceOf(RelicEditorGui.class, view().getTopInventory().getHolder());
        messages(admin);
    }

    private InventoryView view() { return admin.getOpenInventory(); }

    private RelicDefinition relicDef() { return plugin.getRelicManager().getRelic(ID); }

    private YamlConfiguration onDisk(String id) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getConfigManager().getRelicsFolder(), id + ".yml"));
    }

    private void click(int slot, ClickType type) {
        admin.simulateInventoryClick(view(), type, slot);
    }

    /** Sends a chat line through the input manager (async event, so the handler is called directly). */
    private AsyncPlayerChatEvent chat(String text) {
        AsyncPlayerChatEvent e = new AsyncPlayerChatEvent(true, admin, text, Set.of(admin));
        listener(ChatInputManager.class).onChat(e);
        server.getScheduler().performOneTick();
        return e;
    }

    @Test
    @DisplayName("Name: prompt, chat input is consumed, saved, editor reopens")
    void editName() {
        click(10, ClickType.LEFT);
        assertTrue(messages(admin).stream().anyMatch(m -> m.contains("display name")));
        AsyncPlayerChatEvent e = chat("<gold>Shiny Charm");
        assertTrue(e.isCancelled(), "the input must not be broadcast as chat");
        assertEquals("<gold>Shiny Charm", relicDef().getDisplayName());
        assertEquals("<gold>Shiny Charm", onDisk(ID).getString("display-name"));
        assertInstanceOf(RelicEditorGui.class, view().getTopInventory().getHolder());
    }

    @Test
    void editMaterialValidAndInvalid() {
        click(12, ClickType.LEFT);
        chat("diamond sword");
        assertEquals(Material.DIAMOND_SWORD, relicDef().getMaterial());
        assertEquals("DIAMOND_SWORD", onDisk(ID).getString("material"));
        messages(admin);

        click(12, ClickType.LEFT);
        chat("not a material");
        assertEquals(Material.DIAMOND_SWORD, relicDef().getMaterial());
        assertTrue(messages(admin).stream().anyMatch(m -> m.contains("Unknown material")));
    }

    @Test
    void addAndClearLore() {
        int before = relicDef().getLore().size();
        click(14, ClickType.LEFT);
        chat("<gray>A new line");
        assertEquals(before + 1, relicDef().getLore().size());
        assertTrue(onDisk(ID).getStringList("lore").contains("<gray>A new line"));

        click(14, ClickType.SHIFT_LEFT);
        assertTrue(relicDef().getLore().isEmpty());
        assertTrue(onDisk(ID).getStringList("lore").isEmpty());
    }

    @Test
    void editCooldownClampsAndRejectsGarbage() {
        click(30, ClickType.LEFT);
        chat("-5");
        assertEquals(0, relicDef().getCooldownSeconds());
        click(30, ClickType.LEFT);
        chat("45");
        assertEquals(45, relicDef().getCooldownSeconds());
        messages(admin);
        click(30, ClickType.LEFT);
        chat("soon");
        assertEquals(45, relicDef().getCooldownSeconds());
        assertTrue(messages(admin).stream().anyMatch(m -> m.contains("Invalid number")));
    }

    @Test
    @DisplayName("Typing cancel aborts without changing anything or reopening")
    void cancelAborts() {
        String name = relicDef().getDisplayName();
        click(10, ClickType.LEFT);
        assertTrue(chat("CANCEL").isCancelled());
        assertEquals(name, relicDef().getDisplayName());
        AsyncPlayerChatEvent later = chat("hello everyone");
        assertFalse(later.isCancelled(), "after cancelling, normal chat is not swallowed");
    }

    @Test
    void quittingDropsPendingInput() {
        click(10, ClickType.LEFT);
        server.getPluginManager().callEvent(new org.bukkit.event.player.PlayerQuitEvent(admin, "bye"));
        assertFalse(chat("late").isCancelled());
    }

    @Test
    void toggleAuraAndGlow() {
        boolean aura = relicDef().getAura().isEnabled(), glow = relicDef().isGlow();
        click(32, ClickType.LEFT);
        click(34, ClickType.LEFT);
        assertNotEquals(aura, relicDef().getAura().isEnabled());
        assertNotEquals(glow, relicDef().isGlow());
        assertEquals(!glow, onDisk(ID).getBoolean("glow"));
    }

    @Test
    void triggersButtonExplainsYamlEditing() {
        click(28, ClickType.LEFT);
        assertTrue(messages(admin).stream().anyMatch(m -> m.contains("/nr reload")));
    }

    @Test
    void saveButtonConfirms() {
        click(47, ClickType.LEFT);
        assertFalse(messages(admin).isEmpty());
        assertTrue(onDisk(ID).contains("id"));
    }

    @Test
    void duplicateCreatesCopy() {
        click(50, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertNotNull(plugin.getRelicManager().getRelic(ID + "_copy"));
        assertEquals(ID + "_copy", onDisk(ID + "_copy").getString("id"));
    }

    @Test
    void deleteRemovesRelicAndFile() {
        click(48, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertNull(plugin.getRelicManager().getRelic(ID));
        assertFalse(new File(plugin.getConfigManager().getRelicsFolder(), ID + ".yml").exists());
    }

    @Test
    void backReturnsToList() {
        click(53, ClickType.LEFT);
        server.getScheduler().performOneTick();
        assertInstanceOf(RelicListGui.class, view().getTopInventory().getHolder());
    }

    @Test
    @DisplayName("Rarity cycling wraps around through every rarity")
    void rarityWraps() {
        int n = plugin.getRarityManager().getRarities().size();
        String start = relicDef().getRarity();
        for (int i = 0; i < n; i++) click(16, ClickType.LEFT);
        assertEquals(start.toLowerCase(), relicDef().getRarity().toLowerCase());
    }
}
