package dev.aponder.novarelics.relic;

import dev.aponder.novarelics.support.PluginTestBase;
import dev.aponder.novarelics.util.Compat;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Enchantments and effects registered by other plugins (non-minecraft namespaces). Their keys may
 * legally contain '-', and must survive a save/load round trip with their namespace.
 */
class NamespacedKeyTest extends PluginTestBase {

    private static final NamespacedKey LIFE_STEAL = new NamespacedKey("myplugin", "life-steal");

    @Test
    @DisplayName("A custom enchantment key containing '-' resolves as written (not turned into '_')")
    void dashedCustomEnchantmentResolves() {
        Enchantment custom = mock(Enchantment.class);
        try (MockedStatic<Enchantment> reg = mockStatic(Enchantment.class, CALLS_REAL_METHODS)) {
            reg.when(() -> Enchantment.getByKey(any())).thenAnswer(inv ->
                    LIFE_STEAL.equals(inv.getArgument(0)) ? custom : null);
            assertSame(custom, RelicLoader.resolveEnchantment("myplugin:life-steal"));
            assertSame(custom, RelicLoader.resolveEnchantment("MyPlugin:Life-Steal"), "case-insensitive");
        }
    }

    @Test
    void dashedCustomPotionEffectResolves() {
        PotionEffectType custom = mock(PotionEffectType.class);
        NamespacedKey frost = new NamespacedKey("myplugin", "frost-bite");
        try (MockedStatic<PotionEffectType> reg = mockStatic(PotionEffectType.class, CALLS_REAL_METHODS)) {
            reg.when(() -> PotionEffectType.getByKey(any())).thenAnswer(inv ->
                    frost.equals(inv.getArgument(0)) ? custom : null);
            assertSame(custom, Compat.potionEffect("myplugin:frost-bite"));
        }
    }

    @Test
    @DisplayName("Saving keeps a non-minecraft enchantment's namespace; vanilla ones stay short")
    void serializeKeepsNamespace() {
        Enchantment custom = mock(Enchantment.class);
        when(custom.getKey()).thenReturn(LIFE_STEAL);
        Enchantment sharpness = Enchantment.getByKey(NamespacedKey.minecraft("sharpness"));
        RelicDefinition def = new RelicDefinition("keyed");
        def.setMaterial(Material.DIAMOND_SWORD);
        Map<Enchantment, Integer> ench = new LinkedHashMap<>();
        ench.put(custom, 2);
        ench.put(sharpness, 1);
        def.setEnchantments(ench);

        YamlConfiguration out = new YamlConfiguration();
        plugin.getRelicManager().getLoader().serialize(def, out);
        assertEquals(2, out.getInt("enchantments.myplugin:life-steal"));
        assertEquals(1, out.getInt("enchantments.sharpness"));
        assertFalse(out.contains("enchantments.life-steal"), "namespace was dropped: reloads as minecraft:life-steal");
    }
}
