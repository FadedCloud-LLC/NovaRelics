package dev.aponder.novarelics.configuration;

import dev.aponder.novarelics.relic.RelicBuilder;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.relic.RelicLoader;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Less common relic-file shapes: loader, builder, manager and rarity edge cases. */
class RelicEdgeTest extends PluginTestBase {

    private static Enchantment ench(String key) {
        return Enchantment.getByKey(NamespacedKey.minecraft(key));
    }

    @Test
    @DisplayName("NR-047 enchantments load by key or legacy Bukkit name; unknown ones are skipped with a warning")
    void enchantmentsByKeyLegacyNameAndUnknown() {
        installRelic("enchanted", """
                id: enchanted
                material: DIAMOND_SWORD
                glow: true
                enchantments:
                  sharpness: 3
                  DURABILITY: 2
                  not_an_enchantment: 1
                custom-model-data: 1234
                item-flags: [HIDE_ATTRIBUTES]
                """);
        ItemMeta meta = relic("enchanted").getItemMeta();
        assertEquals(3, meta.getEnchantLevel(ench("sharpness")));
        assertEquals(2, meta.getEnchantLevel(ench("unbreaking")), "legacy name DURABILITY = unbreaking");
        assertEquals(2, meta.getEnchants().size());
        assertFalse(meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS), "real enchantments: no hidden glow enchant");
        assertTrue(meta.hasItemFlag(ItemFlag.HIDE_ATTRIBUTES));
        assertEquals(1234, meta.getCustomModelData());
    }

    @Test
    @DisplayName("NR-049 a malformed enchantment name is skipped; the relic and its other enchantments still load")
    void malformedEnchantmentNameDoesNotDropTheRelic() {
        installRelic("spaced", """
                id: spaced
                material: DIAMOND_SWORD
                enchantments:
                  "Fire Aspect": 2
                  "bad key!": 1
                  sharpness: 1
                """);
        ItemMeta meta = relic("spaced").getItemMeta();
        assertEquals(2, meta.getEnchantLevel(ench("fire_aspect")), "spaces are read as underscores");
        assertEquals(1, meta.getEnchantLevel(ench("sharpness")));
        assertEquals(2, meta.getEnchants().size());
    }

    @Test
    void glowWithoutEnchantmentsUsesAHiddenEnchant() {
        installRelic("shiny", "id: shiny\nmaterial: STICK\nglow: true\n");
        ItemMeta meta = relic("shiny").getItemMeta();
        assertTrue(meta.hasEnchants());
        assertTrue(meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS));
    }

    @Test
    void rarityPrefixIsTheFirstLoreLine() {
        installRelic("rare_one", "id: rare_one\nmaterial: STICK\nrarity: legendary\nlore: ['<gray>second']\n");
        List<String> lore = relic("rare_one").getItemMeta().getLore();
        String prefix = plugin.getRarityManager().getRarity("legendary").getPrefix();
        if (prefix != null && !prefix.isEmpty()) {
            assertEquals(2, lore.size());
            assertTrue(lore.get(1).contains("second"));
        } else {
            assertEquals(1, lore.size());
        }
    }

    @Test
    void unknownRarityFallsBackToCommon() {
        assertEquals("common", plugin.getRarityManager().getRarity(null).getId());
        assertEquals("common", plugin.getRarityManager().getRarity("not_a_rarity").getId(), "unknown rarities fall back to common");
        installRelic("odd_rarity", "id: odd_rarity\nmaterial: STICK\nrarity: not_a_rarity\n");
        assertNotNull(relic("odd_rarity"), "an unknown rarity must not break the relic");
    }

    @Test
    @DisplayName("NR-048 a relic file with a YAML error is skipped, not loaded as an empty relic")
    void missingIdUsesTheFileNameAndBrokenFilesAreSkipped() throws Exception {
        File dir = plugin.getConfigManager().getRelicsFolder();
        Files.writeString(new File(dir, "nameless.yml").toPath(), "material: STICK\n");
        Files.writeString(new File(dir, "garbage.yml").toPath(), "id: [unclosed\n  : :\n");
        plugin.reload();
        assertNotNull(plugin.getRelicManager().getRelic("nameless"));
        assertNull(plugin.getRelicManager().getRelic("garbage"));
        assertNotNull(plugin.getRelicManager().getRelic("teleport_crystal"), "one bad file must not stop the rest");
    }

    @Test
    void serializeWritesOptionalFieldsOnlyWhenSet() {
        RelicLoader loader = plugin.getRelicManager().getLoader();
        RelicDefinition plain = new RelicDefinition("plain");
        plain.setMaterial(Material.STICK);
        YamlConfiguration out = new YamlConfiguration();
        loader.serialize(plain, out);
        assertFalse(out.contains("custom-model-data"));
        assertFalse(out.contains("max-charges"));
        assertFalse(out.contains("itemsadder-id"));
        assertFalse(out.contains("recipes"));

        RelicDefinition rich = new RelicDefinition("rich");
        rich.setMaterial(Material.STICK);
        rich.setCustomModelData(7);
        rich.setMaxCharges(3);
        rich.setItemsAdderId("ia:x");
        rich.setEnchantments(new java.util.HashMap<>(Map.of(ench("sharpness"), 2)));
        YamlConfiguration out2 = new YamlConfiguration();
        loader.serialize(rich, out2);
        assertEquals(7, out2.getInt("custom-model-data"));
        assertEquals(3, out2.getInt("max-charges"));
        assertEquals("ia:x", out2.getString("itemsadder-id"));
        assertEquals(2, out2.getInt("enchantments.sharpness"));
        RelicDefinition back = loader.parse(out2, "rich");
        assertEquals(7, back.getCustomModelData());
        assertEquals(2, back.getEnchantments().get(ench("sharpness")));
    }

    @Test
    void saveFailureIsReportedNotThrown() throws Exception {
        RelicDefinition def = new RelicDefinition("blocked");
        def.setMaterial(Material.STICK);
        File asDir = new File(plugin.getConfigManager().getRelicsFolder(), "blocked.yml");
        assertTrue(asDir.mkdirs(), "a directory where the file should go makes the save fail");
        assertFalse(plugin.getRelicManager().getLoader().save(def, asDir));
    }

    @Test
    void managerEdgeCases() {
        var rm = plugin.getRelicManager();
        assertNull(rm.getRelic(null));
        assertEquals("teleport_crystal", rm.getRelic("TELEPORT_CRYSTAL").getId(), "ids are case-insensitive");
        assertFalse(rm.delete("not_a_relic"));
        RelicDefinition bad = new RelicDefinition("../escape");
        assertFalse(rm.save(bad), "invalid ids are never written");
        assertNull(rm.duplicate("not_a_relic", "copy"));
        assertNull(rm.duplicate("teleport_crystal", "Bad Id!"));
        assertNull(rm.getRelicFromItem(new ItemStack(Material.STICK)));
        assertNull(rm.getRelicFromItem(null));
    }

    @Test
    void relicTagHelpersHandleEmptyItems() {
        assertFalse(RelicBuilder.isRelic(null));
        assertFalse(RelicBuilder.isRelic(new ItemStack(Material.AIR)));
        assertNull(RelicBuilder.getRelicId(new ItemStack(Material.AIR)));
        assertNull(RelicBuilder.getRelicId(new ItemStack(Material.STONE)));
    }

    @Test
    void emptyRaritiesFileFallsBackToBuiltInRarities() throws Exception {
        File f = new File(plugin.getDataFolder(), "rarities.yml");
        Files.writeString(f.toPath(), "something-else: true\n");
        plugin.reload();
        assertTrue(plugin.getRarityManager().getRarities().size() >= 7);
        Files.writeString(f.toPath(), "rarities:\n  broken: 5\n");
        plugin.reload();
        assertNotNull(plugin.getRarityManager().getRarity("common"), "no valid entries: defaults are used");
    }
}
