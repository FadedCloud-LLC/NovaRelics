package dev.aponder.novarelics.texture;

import dev.aponder.novarelics.relic.RelicDefinition;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** TextureManager without any item plugin installed: skull textures and the material fallback. */
class TextureResolutionTest extends PluginTestBase {

    private static final String URL = "https://textures.minecraft.net/texture/"
            + "4a3c3b9a5e2b4c1d0f6e7a8b9c0d1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8d";

    private ItemStack resolve(RelicDefinition def) {
        return plugin.getTextureManager().resolve(def);
    }

    private static RelicDefinition def(Material m) {
        RelicDefinition d = new RelicDefinition("t");
        d.setMaterial(m);
        return d;
    }

    @Test
    void emptyIdsAreTreatedAsAbsent() {
        RelicDefinition d = def(Material.BLAZE_ROD);
        d.setItemsAdderId("");
        d.setOraxenId("");
        d.setNexoId("");
        d.setHeadDatabaseId("");
        d.setSkullTexture("");
        assertEquals(Material.BLAZE_ROD, resolve(d).getType());
    }

    @Test
    void idsForMissingPluginsFallThroughToTheMaterial() {
        RelicDefinition d = def(Material.BLAZE_ROD);
        d.setItemsAdderId("ia:x");
        d.setOraxenId("ox");
        d.setNexoId("nx");
        d.setHeadDatabaseId("1");
        assertEquals(Material.BLAZE_ROD, resolve(d).getType());
    }

    @Test
    void airOrMissingMaterialBecomesPaper() {
        assertEquals(Material.PAPER, resolve(def(Material.AIR)).getType());
        assertEquals(Material.PAPER, resolve(def(null)).getType());
    }

    @Test
    void skullTextureFromUrlOrBase64() {
        RelicDefinition byUrl = def(Material.STICK);
        byUrl.setSkullTexture(URL);
        assertEquals(Material.PLAYER_HEAD, resolve(byUrl).getType());

        RelicDefinition plainHttp = def(Material.STICK);
        plainHttp.setSkullTexture(URL.replace("https://", "http://"));
        assertEquals(Material.PLAYER_HEAD, resolve(plainHttp).getType());

        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + URL + "\"}}}";
        RelicDefinition byB64 = def(Material.STICK);
        byB64.setSkullTexture(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(Material.PLAYER_HEAD, resolve(byB64).getType());
    }

    @Test
    void messagePrefixFallsBackWhenTheLanguageFileHasNone() {
        plugin.getConfigManager().getMainConfig();   // loaded
        String withPrefix = plugin.getConfigManager().getMessage("no-permission");
        assertFalse(withPrefix.contains("<prefix>"), "the <prefix> placeholder is always substituted");
        assertEquals("definitely_not_a_message_key", plugin.getConfigManager().getMessage("definitely_not_a_message_key"),
                "unknown keys come back as the key itself, never null");
    }
}
