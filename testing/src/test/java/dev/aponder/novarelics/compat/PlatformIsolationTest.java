package dev.aponder.novarelics.compat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import dev.aponder.novarelics.support.api.PluginReferences;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * NR-003: the shipped jar must be loadable on Spigot. Any future Paper-only code belongs in an
 * isolated package (dev.aponder.novarelics.platform.paper), and Adventure is shaded and relocated
 * to dev.aponder.novarelics.libs.kyori instead of being referenced directly.
 */
class PlatformIsolationTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importProduction() {
        // The shipped jar: Adventure is relocated there at packaging time (NR-003)
        try {
            classes = new ClassFileImporter()
                    .importJar(new java.util.jar.JarFile(PluginReferences.shippedJar().toFile()));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    @DisplayName("NR-003 core code does not use Paper-only API packages")
    void coreDoesNotDependOnPaperPackages() {
        ArchRule rule = noClasses().that().resideInAPackage("dev.aponder.novarelics..")
                .and().resideOutsideOfPackage("dev.aponder.novarelics.platform.paper..")
                .should().dependOnClassesThat().resideInAnyPackage("io.papermc..", "com.destroystokyo..");
        rule.check(classes);
    }

    @Test
    @DisplayName("NR-003 core code does not use un-relocated Adventure (absent on Spigot)")
    void coreDoesNotDependOnUnrelocatedAdventure() {
        ArchRule rule = noClasses().that().resideInAPackage("dev.aponder.novarelics..")
                .and().resideOutsideOfPackage("dev.aponder.novarelics.platform.paper..")
                .should().dependOnClassesThat().resideInAPackage("net.kyori..");
        rule.check(classes);
    }
}
