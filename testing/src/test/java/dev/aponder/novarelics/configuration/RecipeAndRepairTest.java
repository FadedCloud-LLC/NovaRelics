package dev.aponder.novarelics.configuration;

import dev.aponder.novarelics.ability.AbilityConfig;
import dev.aponder.novarelics.ability.AbilityContext;
import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.trigger.TriggerType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.Damageable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** NR-021: recipes from relic YAML and FULL_REPAIR allowed-items. */
class RecipeAndRepairTest extends PluginTestBase {

    private static final String CRAFTABLE = """
            id: craftable
            material: STICK
            recipes:
              - type: SHAPED
                shape: ["DID", " S ", " S "]
                ingredients:
                  D: DIAMOND
                  I: IRON_INGOT
                  S: STICK
              - type: SHAPELESS
                amount: 2
                ingredients: [GOLD_INGOT, REDSTONE]
            """;

    @Test
    @DisplayName("NR-021 recipes declared in a relic file are registered and produce the relic")
    void recipesRegister() {
        installRelic("craftable", CRAFTABLE);
        var shaped = Bukkit.getRecipe(new NamespacedKey(plugin, "craftable_recipe_0"));
        var shapeless = Bukkit.getRecipe(new NamespacedKey(plugin, "craftable_recipe_1"));
        assertInstanceOf(ShapedRecipe.class, shaped);
        assertInstanceOf(ShapelessRecipe.class, shapeless);
        assertEquals("craftable", relicId(shaped.getResult()));
        assertEquals(2, shapeless.getResult().getAmount());
        assertEquals(Material.DIAMOND, ((ShapedRecipe) shaped).getIngredientMap().get('D').getType());
    }

    @Test
    void reloadReplacesRecipesWithoutDuplicates() {
        installRelic("craftable", CRAFTABLE);
        assertDoesNotThrow(() -> { plugin.reload(); plugin.reload(); });
        assertNotNull(Bukkit.getRecipe(new NamespacedKey(plugin, "craftable_recipe_0")));
    }

    @Test
    void recipesSurviveSaveAndDuplicate() {
        installRelic("craftable", CRAFTABLE);
        RelicDefinition copy = plugin.getRelicManager().duplicate("craftable", "craftable_copy");
        assertTrue(copy.getCustomData().get("recipes") instanceof List<?> l && l.size() == 2);
    }

    @Test
    void recipesDisabledInConfig() {
        plugin.getConfig().set("recipes.enabled", false);
        plugin.saveConfig();
        installRelic("craftable", CRAFTABLE);
        assertNull(Bukkit.getRecipe(new NamespacedKey(plugin, "craftable_recipe_0")));
    }

    private boolean prepareRepair(Material item, List<String> allowed) {
        ItemStack tool = new ItemStack(item);
        Damageable d = (Damageable) tool.getItemMeta();
        d.setDamage(50);
        tool.setItemMeta(d);
        AnvilInventory inv = mock(AnvilInventory.class);
        when(inv.getItem(0)).thenReturn(tool);
        PrepareAnvilEvent event = mock(PrepareAnvilEvent.class);
        when(event.getInventory()).thenReturn(inv);
        AbilityContext ctx = new AbilityContext(player(), new RelicDefinition("t"), null, TriggerType.ANVIL, event);
        return plugin.getAbilityRegistry().firePrepare(new AbilityConfig("FULL_REPAIR", Map.of("allowed-items", allowed)), ctx);
    }

    @Test
    @DisplayName("NR-021 FULL_REPAIR honours allowed-items")
    void allowedItemsRestrictsRepair() {
        assertTrue(prepareRepair(Material.DIAMOND_SWORD, List.of("DIAMOND_SWORD")));
        assertFalse(prepareRepair(Material.IRON_SWORD, List.of("DIAMOND_SWORD")));
        assertTrue(prepareRepair(Material.IRON_SWORD, List.of()), "empty list allows everything");
    }
}
