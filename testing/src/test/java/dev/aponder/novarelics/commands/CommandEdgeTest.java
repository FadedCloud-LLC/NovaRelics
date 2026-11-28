package dev.aponder.novarelics.commands;

import dev.aponder.novarelics.command.NovaRelicsCommand;
import dev.aponder.novarelics.command.SubCommand;
import dev.aponder.novarelics.support.PluginTestBase;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Usage errors, tab completion and less common paths of every sub-command. */
class CommandEdgeTest extends PluginTestBase {

    private PlayerMock admin;
    private PluginCommand cmd;

    @BeforeEach
    void setUp() {
        admin = op();
        cmd = plugin.getCommand("novarelics");
        messages(admin);
    }

    private List<String> run(String line) {
        server.dispatchCommand(admin, line);
        return messages(admin);
    }

    private List<String> tab(PlayerMock who, String... args) {
        return cmd.getTabCompleter().onTabComplete(who, cmd, "nr", args);
    }

    private static boolean anyContains(List<String> msgs, String needle) {
        return msgs.stream().anyMatch(m -> m.contains(needle));
    }

    @Test
    void everySubCommandDescribesItself() {
        for (SubCommand s : ((NovaRelicsCommand) cmd.getExecutor()).getSubCommands().values()) {
            assertFalse(s.getName().isBlank());
            assertTrue(s.getUsage().startsWith("/nr " + s.getName()), s.getUsage());
            assertFalse(s.getDescription().isBlank(), s.getName());
        }
    }

    @ParameterizedTest(name = "/nr {0} without arguments prints usage")
    @ValueSource(strings = {"give", "take x", "take", "create", "delete", "import", "export", "info"})
    void missingArgumentsPrintUsage(String line) {
        List<String> out = run("nr " + line);
        assertTrue(anyContains(out, "Usage"), line + " -> " + out);
    }

    @Test
    void takeUnknownPlayerAndRelic() {
        assertTrue(anyContains(run("nr take nobody teleport_crystal"), "nobody"));
        assertTrue(anyContains(run("nr take " + admin.getName() + " not_a_relic"), "not_a_relic"));
    }

    @Test
    @DisplayName("take empties the slot when the last relic is removed, and leaves other relics alone")
    void takeLastOne() {
        PlayerMock target = player();
        run("nr give " + target.getName() + " teleport_crystal 1");
        run("nr give " + target.getName() + " ore_charm 1");
        run("nr take " + target.getName() + " teleport_crystal");
        assertEquals(0, count(target.getInventory(), "teleport_crystal"));
        assertEquals(1, count(target.getInventory(), "ore_charm"));
    }

    @Test
    void exportUnknownAndRoundTripThroughImport() throws Exception {
        assertTrue(anyContains(run("nr export not_a_relic"), "not_a_relic"));
        run("nr export teleport_crystal");
        File exported = new File(plugin.getDataFolder(), "exports/teleport_crystal.yml");
        assertTrue(exported.isFile());
        run("nr export teleport_crystal");   // re-export overwrites cleanly
        assertEquals("teleport_crystal", YamlConfiguration.loadConfiguration(exported).getString("id"));
    }

    @Test
    void importAcceptsYmlSuffixAndRejectsBadFiles() throws Exception {
        File relics = plugin.getConfigManager().getRelicsFolder();
        Files.writeString(new File(relics, "fresh.yml").toPath(), "id: fresh\ndisplay-name: Fresh\nmaterial: STICK\n");
        run("nr import fresh.yml");
        assertNotNull(plugin.getRelicManager().getRelic("fresh"));

        Files.writeString(new File(relics, "evil.yml").toPath(), "id: '../../evil'\nmaterial: STICK\n");
        List<String> out = run("nr import evil");
        assertNull(plugin.getRelicManager().getRelic("../../evil"));
        assertTrue(anyContains(out, "invalid relic id"), out.toString());

        Files.writeString(new File(relics, "broken.yml").toPath(), "id: [unclosed\n");
        assertFalse(run("nr import broken").isEmpty(), "a parse failure is reported");
    }

    @Test
    void tabCompletionOfArguments() {
        PlayerMock other = player();
        String prefix = other.getName().substring(0, 2);
        assertTrue(tab(admin, "take", prefix).contains(other.getName()));
        assertEquals(List.of("teleport_crystal"), tab(admin, "take", other.getName(), "telep"));
        assertTrue(tab(admin, "take", "a", "b", "c").isEmpty());
        assertEquals(List.of("teleport_crystal"), tab(admin, "export", "telep"));
        assertTrue(tab(admin, "export", "a", "b").isEmpty());
        assertTrue(tab(admin, "import", "ore").contains("ore_charm"));
        assertTrue(tab(admin, "import", "a", "b").isEmpty());
        assertTrue(tab(admin, "nonsense", "x").isEmpty());
    }

    @Test
    @DisplayName("NR-043 argument completion is hidden for commands the sender cannot run")
    void argumentCompletionRequiresPermission() {
        PlayerMock p = player();
        assertTrue(tab(p, "give", "").isEmpty(), "player names leaked through /nr give completion");
        assertTrue(tab(p, "delete", "").isEmpty(), "relic ids leaked through /nr delete completion");
        assertTrue(tab(p, "export", "").isEmpty());
        assertFalse(tab(p, "info", "").isEmpty(), "public commands still complete");
    }
}
