package dev.aponder.novarelics.configuration;

import dev.aponder.novarelics.support.PluginTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;

/** Community translations that are not bundled in the jar, and missing language files. */
class LanguageFallbackTest extends PluginTestBase {

    private void useLanguage(String lang) {
        plugin.getConfig().set("language", lang);
        plugin.saveConfig();
        plugin.reload();
    }

    @Test
    @DisplayName("A custom language file only needs the keys it translates; the rest come from English")
    void partialCustomLanguage() throws Exception {
        File f = new File(plugin.getDataFolder(), "language/pirate.yml");
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), "prefix: \"[Arr]\"\nno-permission: \"<prefix> Ye can't do that\"\n");
        useLanguage("pirate");
        assertEquals("[Arr] Ye can't do that", plugin.getConfigManager().getMessage("no-permission"));
        String english = plugin.getConfigManager().getMessage("unknown-command");
        assertNotEquals("unknown-command", english, "untranslated keys fall back to English, not the raw key");
        assertTrue(english.startsWith("[Arr]"), "the custom prefix is still used");
    }

    @Test
    void customLanguageWithoutPrefixUsesTheEnglishPrefix() throws Exception {
        File f = new File(plugin.getDataFolder(), "language/bare.yml");
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), "no-permission: \"<prefix> nope\"\n");
        useLanguage("bare");
        String msg = plugin.getConfigManager().getMessage("no-permission");
        assertTrue(msg.endsWith(" nope"));
        assertFalse(msg.contains("<prefix>"));
    }

    @Test
    void missingLanguageFileFallsBackToEnglish() {
        useLanguage("klingon");
        assertNotEquals("no-permission", plugin.getConfigManager().getMessage("no-permission"));
        assertTrue(plugin.isEnabled());
    }
}
