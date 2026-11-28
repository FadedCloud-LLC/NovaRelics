package dev.aponder.novarelics.configuration;

import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Recipe shapes that are valid but unusual, and malformed ones that must be skipped safely. */
class RecipeEdgeTest extends PluginTestBase {

    private NamespacedKey key(String id, int i) { return new NamespacedKey(plugin, id + "_recipe_" + i); }

    @Test
    void furnaceRecipeWithDefaultsAndCustomValues() {
        installRelic("smelted", """
                id: smelted
                material: STICK
                recipes:
                  - type: FURNACE
                    input: DIAMOND_BLOCK
                  - type: FURNACE
                    input: EMERALD_BLOCK
                    experience: 2.5
                    cook-time: 400
                """);
        FurnaceRecipe a = (FurnaceRecipe) Bukkit.getRecipe(key("smelted", 0));
        FurnaceRecipe b = (FurnaceRecipe) Bukkit.getRecipe(key("smelted", 1));
        assertEquals(Material.DIAMOND_BLOCK, a.getInput().getType());
        assertEquals(200, a.getCookingTime());
        assertEquals(2.5f, b.getExperience(), 1e-6);
        assertEquals(400, b.getCookingTime());
        assertEquals("smelted", relicId(a.getResult()));
    }

    @Test
    void malformedRecipesAreSkippedAndTheRestStillRegister() {
        installRelic("messy", """
                id: messy
                material: STICK
                recipes:
                  - type: SHAPED
                  - type: SHAPELESS
                  - type: FURNACE
                    input: NOT_A_MATERIAL
                  - type: SHAPED
                    shape: ["AB"]
                    ingredients:
                      A: DIAMOND
                      Z: STICK
                  - type: STONECUTTER
                    input: STONE
                  - type: SHAPELESS
                    ingredients: [GOLD_INGOT, NOT_A_MATERIAL]
                """);
        assertNull(Bukkit.getRecipe(key("messy", 0)), "shaped without a shape");
        assertNull(Bukkit.getRecipe(key("messy", 1)), "shapeless without ingredients");
        assertNull(Bukkit.getRecipe(key("messy", 2)), "furnace with an unknown input");
        assertNull(Bukkit.getRecipe(key("messy", 3)), "symbol Z is not in the shape");
        assertNull(Bukkit.getRecipe(key("messy", 4)), "unsupported type");
        assertNotNull(Bukkit.getRecipe(key("messy", 5)), "valid ingredients are kept, unknown ones dropped");
        assertTrue(plugin.isEnabled());
    }
}
