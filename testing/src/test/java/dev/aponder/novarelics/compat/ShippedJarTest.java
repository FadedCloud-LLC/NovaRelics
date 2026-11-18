package dev.aponder.novarelics.compat;

import dev.aponder.novarelics.support.api.PluginReferences;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

/** NR-023 / NR-003: what the jar ships. */
class ShippedJarTest {

    @Test
    @DisplayName("NR-023 the jar bundles only the plugin and its relocated libraries")
    void onlyPluginAndRelocatedLibraries() throws Exception {
        try (ZipFile zip = new ZipFile(PluginReferences.shippedJar().toFile())) {
            List<String> foreign = zip.stream().map(e -> e.getName())
                    .filter(n -> n.endsWith(".class"))
                    .filter(n -> !n.startsWith("dev/aponder/novarelics/"))
                    .filter(n -> !n.startsWith("META-INF/versions/"))
                    .toList();
            assertEquals(List.of(), foreign, "un-relocated classes in the jar");
            assertTrue(zip.stream().noneMatch(e -> e.getName().startsWith("org/sqlite/")), "SQLite comes from the server");
            assertNotNull(zip.getEntry("dev/aponder/novarelics/libs/kyori/adventure/text/Component.class"), "Adventure bundled");
        }
    }

    @Test
    void jarIsSmall() throws Exception {
        long size = Files.size(PluginReferences.shippedJar());
        assertTrue(size < 3_000_000, "jar is " + size + " bytes");
    }
}
